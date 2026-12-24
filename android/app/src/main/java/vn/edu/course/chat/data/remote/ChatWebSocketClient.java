package vn.edu.course.chat.data.remote;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.annotations.SerializedName;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;
import vn.edu.course.chat.data.remote.dto.CallSignalDto;
import vn.edu.course.chat.data.remote.dto.MessageDto;
import vn.edu.course.chat.data.remote.dto.ReceiptUpdatedEventDto;
import vn.edu.course.chat.session.TokenStore;

public final class ChatWebSocketClient {
    private static final String TAG = "ChatWebSocketClient";
    private static final int MAX_RECONNECT_DELAY_SECONDS = 30;
    private static final Gson GSON = new Gson();

    public enum State {
        CONNECTING,
        CONNECTED,
        RECONNECTING,
        AUTHENTICATION_REQUIRED,
        ERROR,
        PAUSED
    }

    public interface Listener {
        void onStateChanged(State state);

        void onMessage(MessageDto message);

        default void onMessageRecalled(MessageDto message) {
        }

        void onReceiptUpdated(ReceiptUpdatedEventDto receipt);

        default void onCallSignal(CallSignalDto signal) {
        }

        default void onCallAudio(CallSignalDto signal) {
        }

        void onReconnected();

        void onError(Throwable error);
    }

    private final Object lock = new Object();
    private final String baseUrl;
    private final TokenStore tokenStore;
    private final Listener listener;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService tokenExecutor = Executors.newSingleThreadExecutor();
    private final ScheduledExecutorService reconnectExecutor =
            Executors.newSingleThreadScheduledExecutor();
    private final OkHttpClient client = new OkHttpClient.Builder()
            .pingInterval(30, TimeUnit.SECONDS)
            .build();
    private boolean active;
    private boolean disposed;
    private boolean hasConnected;
    private int reconnectAttempts;
    private long generation;
    private WebSocket webSocket;
    private ScheduledFuture<?> reconnectTask;

    public ChatWebSocketClient(String baseUrl, TokenStore tokenStore, Listener listener) {
        this.baseUrl = Objects.requireNonNull(baseUrl, "baseUrl");
        this.tokenStore = Objects.requireNonNull(tokenStore, "tokenStore");
        this.listener = Objects.requireNonNull(listener, "listener");
    }

    public void start() {
        long currentGeneration;
        synchronized (lock) {
            if (active || disposed) {
                return;
            }
            active = true;
            currentGeneration = ++generation;
        }
        notifyState(State.CONNECTING, currentGeneration);
        connectWithStoredToken(currentGeneration);
    }

    public void stop() {
        WebSocket currentSocket;
        synchronized (lock) {
            if (!active) {
                return;
            }
            active = false;
            generation++;
            if (reconnectTask != null) {
                reconnectTask.cancel(false);
                reconnectTask = null;
            }
            currentSocket = webSocket;
            webSocket = null;
        }
        if (currentSocket != null) {
            currentSocket.close(1000, "Chat screen stopped");
        }
        notifyState(State.PAUSED, currentGeneration());
    }

    public void dispose() {
        stop();
        synchronized (lock) {
            if (disposed) {
                return;
            }
            disposed = true;
        }
        tokenExecutor.shutdownNow();
        reconnectExecutor.shutdownNow();
        client.dispatcher().executorService().shutdown();
        client.connectionPool().evictAll();
    }

    public boolean sendJson(Object payload) {
        WebSocket currentSocket;
        synchronized (lock) {
            if (!active || disposed || webSocket == null) {
                return false;
            }
            currentSocket = webSocket;
        }
        return currentSocket.send(GSON.toJson(payload));
    }

    static String buildWebSocketUrl(String baseUrl) {
        HttpUrl base = HttpUrl.parse(baseUrl);
        if (base == null) {
            throw new IllegalArgumentException("A valid base URL is required.");
        }

        String socketScheme;
        if ("http".equals(base.scheme())) {
            socketScheme = "ws";
        } else if ("https".equals(base.scheme())) {
            socketScheme = "wss";
        } else {
            throw new IllegalArgumentException("WebSocket base URL must use HTTP or HTTPS.");
        }

        HttpUrl endpoint = base.newBuilder()
                .encodedPath("/ws")
                .query(null)
                .build();
        return socketScheme + endpoint.toString().substring(base.scheme().length());
    }

    static MessageDto parseMessageEvent(String eventJson) {
        return parseMessageEventOfType(eventJson, "message.created");
    }

    static MessageDto parseMessageRecalledEvent(String eventJson) {
        return parseMessageEventOfType(eventJson, "message.recalled");
    }

    private static MessageDto parseMessageEventOfType(String eventJson, String expectedType) {
        try {
            MessageCreatedEvent event = GSON.fromJson(
                    eventJson,
                    MessageCreatedEvent.class
            );
            if (event == null || !expectedType.equals(event.type)) {
                return null;
            }
            if (event.message == null
                    || event.message.id == null
                    || event.message.conversationId == null
                    || event.message.senderId == null) {
                throw new IllegalArgumentException("WebSocket message event is incomplete.");
            }
            return event.message;
        } catch (JsonParseException error) {
            throw new IllegalArgumentException("WebSocket event is not valid JSON.", error);
        }
    }

    static ReceiptUpdatedEventDto parseReceiptEvent(String eventJson) {
        try {
            ReceiptEvent event = GSON.fromJson(eventJson, ReceiptEvent.class);
            if (event == null || !"receipt.updated".equals(event.type)) {
                return null;
            }
            if (event.conversationId == null
                    || event.userId == null
                    || event.messageId == null
                    || event.readAt == null) {
                throw new IllegalArgumentException(
                        "WebSocket receipt event is incomplete."
                );
            }
            ReceiptUpdatedEventDto receipt = new ReceiptUpdatedEventDto();
            receipt.conversationId = event.conversationId;
            receipt.userId = event.userId;
            receipt.messageId = event.messageId;
            receipt.readAt = event.readAt;
            return receipt;
        } catch (JsonParseException error) {
            throw new IllegalArgumentException("WebSocket event is not valid JSON.", error);
        }
    }

    static CallSignalDto parseCallSignal(String eventJson) {
        try {
            CallSignalDto signal = GSON.fromJson(eventJson, CallSignalDto.class);
            if (signal == null || signal.type == null || !signal.type.startsWith("call.")) {
                return null;
            }
            return signal;
        } catch (JsonParseException error) {
            return null;
        }
    }

    private void connectWithStoredToken(long connectionGeneration) {
        tokenExecutor.execute(() -> {
            if (!isActive(connectionGeneration)) {
                return;
            }
            String accessToken;
            try {
                accessToken = tokenStore.getAccessToken();
            } catch (GeneralSecurityException | IOException error) {
                failPermanently(State.ERROR, error, connectionGeneration);
                return;
            }

            if (accessToken == null || accessToken.trim().isEmpty()) {
                failPermanently(
                        State.AUTHENTICATION_REQUIRED,
                        new IOException("No saved access token is available."),
                        connectionGeneration
                );
                return;
            }

            if (!isActive(connectionGeneration)) {
                return;
            }

            Request request;
            try {
                request = new Request.Builder()
                        .url(buildWebSocketUrl(baseUrl))
                        .header("Authorization", "Bearer " + accessToken)
                        .build();
            } catch (IllegalArgumentException error) {
                failPermanently(State.ERROR, error, connectionGeneration);
                return;
            }

            WebSocket newSocket = client.newWebSocket(
                    request,
                    new SocketListener(connectionGeneration)
            );
            synchronized (lock) {
                if (active && generation == connectionGeneration) {
                    webSocket = newSocket;
                } else {
                    newSocket.cancel();
                }
            }
        });
    }

    private void scheduleReconnect(long connectionGeneration) {
        int delaySeconds;
        synchronized (lock) {
            if (!active
                    || generation != connectionGeneration
                    || reconnectTask != null && !reconnectTask.isDone()) {
                return;
            }
            int exponent = Math.min(reconnectAttempts, 5);
            delaySeconds = Math.min(1 << exponent, MAX_RECONNECT_DELAY_SECONDS);
            reconnectAttempts++;
            reconnectTask = reconnectExecutor.schedule(() -> {
                synchronized (lock) {
                    reconnectTask = null;
                    if (!active || generation != connectionGeneration) {
                        return;
                    }
                }
                connectWithStoredToken(connectionGeneration);
            }, delaySeconds, TimeUnit.SECONDS);
        }
        notifyState(State.RECONNECTING, connectionGeneration);
    }

    private void failPermanently(
            State state,
            Throwable error,
            long connectionGeneration
    ) {
        synchronized (lock) {
            if (!active || generation != connectionGeneration) {
                return;
            }
            active = false;
            if (reconnectTask != null) {
                reconnectTask.cancel(false);
                reconnectTask = null;
            }
        }
        notifyState(state, connectionGeneration);
        mainHandler.post(() -> {
            if (isCurrent(connectionGeneration)) {
                listener.onError(error);
            }
        });
    }

    private boolean isActive(long connectionGeneration) {
        synchronized (lock) {
            return active && generation == connectionGeneration;
        }
    }

    private boolean isCurrent(long connectionGeneration) {
        synchronized (lock) {
            return generation == connectionGeneration;
        }
    }

    private long currentGeneration() {
        synchronized (lock) {
            return generation;
        }
    }

    private void notifyState(State state, long connectionGeneration) {
        mainHandler.post(() -> {
            if (isCurrent(connectionGeneration)) {
                listener.onStateChanged(state);
            }
        });
    }

    private void notifyMessage(MessageDto message, long connectionGeneration) {
        mainHandler.post(() -> {
            if (isActive(connectionGeneration)) {
                listener.onMessage(message);
            }
        });
    }

    private void notifyMessageRecalled(MessageDto message, long connectionGeneration) {
        mainHandler.post(() -> {
            if (isActive(connectionGeneration)) {
                listener.onMessageRecalled(message);
            }
        });
    }

    private void notifyReceipt(
            ReceiptUpdatedEventDto receipt,
            long connectionGeneration
    ) {
        mainHandler.post(() -> {
            if (isActive(connectionGeneration)) {
                listener.onReceiptUpdated(receipt);
            }
        });
    }

    private final class SocketListener extends WebSocketListener {
        private final long connectionGeneration;

        private SocketListener(long connectionGeneration) {
            this.connectionGeneration = connectionGeneration;
        }

        @Override
        public void onOpen(WebSocket socket, Response response) {
            if (!isActive(connectionGeneration)) {
                socket.cancel();
                return;
            }

            boolean reconnected;
            synchronized (lock) {
                webSocket = socket;
                reconnected = hasConnected;
                hasConnected = true;
                reconnectAttempts = 0;
            }
            notifyState(State.CONNECTED, connectionGeneration);
            if (reconnected) {
                mainHandler.post(() -> {
                    if (isActive(connectionGeneration)) {
                        listener.onReconnected();
                    }
                });
            }
        }

        @Override
        public void onMessage(WebSocket socket, String text) {
            if (!isActive(connectionGeneration)) {
                return;
            }
            try {
                MessageDto message = parseMessageEvent(text);
                if (message != null) {
                    notifyMessage(message, connectionGeneration);
                }
                MessageDto recalledMessage = parseMessageRecalledEvent(text);
                if (recalledMessage != null) {
                    notifyMessageRecalled(recalledMessage, connectionGeneration);
                }
                ReceiptUpdatedEventDto receipt = parseReceiptEvent(text);
                if (receipt != null) {
                    notifyReceipt(receipt, connectionGeneration);
                }
                CallSignalDto callSignal = parseCallSignal(text);
                if (callSignal != null) {
                    if ("call.audio".equals(callSignal.type)) {
                        listener.onCallAudio(callSignal);
                    } else {
                        mainHandler.post(() -> {
                            if (isActive(connectionGeneration)) {
                                listener.onCallSignal(callSignal);
                            }
                        });
                    }
                }
            } catch (IllegalArgumentException error) {
                Log.e(TAG, "Unable to parse WebSocket event.", error);
                mainHandler.post(() -> {
                    if (isActive(connectionGeneration)) {
                        listener.onError(error);
                    }
                });
            }
        }

        @Override
        public void onClosing(WebSocket socket, int code, String reason) {
            if (code == 4401) {
                failPermanently(
                        State.AUTHENTICATION_REQUIRED,
                        new IOException("The WebSocket access token was rejected."),
                        connectionGeneration
                );
                return;
            }
            socket.close(code, reason);
        }

        @Override
        public void onClosed(WebSocket socket, int code, String reason) {
            if (isActive(connectionGeneration)) {
                scheduleReconnect(connectionGeneration);
            }
        }

        @Override
        public void onFailure(WebSocket socket, Throwable error, Response response) {
            if (!isActive(connectionGeneration)) {
                return;
            }
            if (response != null && (response.code() == 401 || response.code() == 403)) {
                failPermanently(
                        State.AUTHENTICATION_REQUIRED,
                        error,
                        connectionGeneration
                );
                return;
            }
            scheduleReconnect(connectionGeneration);
        }
    }

    private static final class MessageCreatedEvent {
        String type;
        MessageDto message;
    }

    private static final class ReceiptEvent {
        String type;
        @SerializedName("conversation_id")
        String conversationId;
        @SerializedName("user_id")
        String userId;
        @SerializedName("message_id")
        String messageId;
        @SerializedName("read_at")
        Long readAt;
    }
}
