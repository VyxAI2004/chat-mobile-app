package vn.edu.course.chat.ui.chat;

import android.app.Application;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import vn.edu.course.chat.BuildConfig;
import vn.edu.course.chat.ChatApp;
import vn.edu.course.chat.data.remote.ChatWebSocketClient;
import vn.edu.course.chat.data.remote.MediaUploadFile;
import vn.edu.course.chat.data.remote.dto.MessageDto;
import vn.edu.course.chat.data.remote.dto.UserDto;
import vn.edu.course.chat.data.repository.ConversationRepository;

public class ChatViewModel extends AndroidViewModel {
    private final ConversationRepository conversationRepository;
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> sending = new MutableLiveData<>(false);
    private final MutableLiveData<List<MessageDto>> messages = new MutableLiveData<>();
    private final MutableLiveData<MessageDto> sentMessage = new MutableLiveData<>();
    private final MutableLiveData<Throwable> error = new MutableLiveData<>();
    private final MutableLiveData<Throwable> sendError = new MutableLiveData<>();
    private final MutableLiveData<ChatWebSocketClient.State> realtimeState =
            new MutableLiveData<>(ChatWebSocketClient.State.PAUSED);
    private final MutableLiveData<Throwable> realtimeError = new MutableLiveData<>();
    private final ChatApp chatApp;
    private final ExecutorService mediaPreparationExecutor =
            Executors.newSingleThreadExecutor();
    private String conversationId;
    private String currentUserId;
    private String pendingClientId;
    private String pendingText;
    private boolean requestStarted;
    private ChatWebSocketClient webSocketClient;

    public ChatViewModel(@NonNull Application application) {
        super(application);
        chatApp = (ChatApp) application;
        conversationRepository = chatApp.getConversationRepository();
    }

    public void startRealtime() {
        if (webSocketClient != null) {
            webSocketClient.start();
            return;
        }
        webSocketClient = new ChatWebSocketClient(
                BuildConfig.BASE_URL,
                chatApp.getTokenStore(),
                new ChatWebSocketClient.Listener() {
                    @Override
                    public void onStateChanged(ChatWebSocketClient.State state) {
                        realtimeState.setValue(state);
                    }

                    @Override
                    public void onMessage(MessageDto message) {
                        if (message.conversationId.equals(conversationId)) {
                            addMessage(message);
                        }
                    }

                    @Override
                    public void onReconnected() {
                        refreshMessagesAfterReconnect();
                    }

                    @Override
                    public void onError(Throwable requestError) {
                        realtimeError.setValue(requestError);
                    }
                }
        );
        webSocketClient.start();
    }

    public void stopRealtime() {
        if (webSocketClient != null) {
            webSocketClient.stop();
        }
    }

    public LiveData<Boolean> getLoading() {
        return loading;
    }

    public LiveData<Boolean> getSending() {
        return sending;
    }

    public LiveData<List<MessageDto>> getMessages() {
        return messages;
    }

    public LiveData<MessageDto> getSentMessage() {
        return sentMessage;
    }

    public void consumeSentMessage() {
        sentMessage.setValue(null);
    }

    public LiveData<Throwable> getRealtimeError() {
        return realtimeError;
    }

    public void consumeRealtimeError() {
        realtimeError.setValue(null);
    }

    public LiveData<Throwable> getError() {
        return error;
    }

    public LiveData<Throwable> getSendError() {
        return sendError;
    }

    public LiveData<ChatWebSocketClient.State> getRealtimeState() {
        return realtimeState;
    }

    public String getCurrentUserId() {
        return currentUserId;
    }

    public void loadMessages(String requestedConversationId) {
        conversationId = requestedConversationId;
        requestStarted = true;
        loading.setValue(true);
        error.setValue(null);

        conversationRepository.getCurrentUser(new ConversationRepository.UserCallback() {
            @Override
            public void onSuccess(UserDto user) {
                currentUserId = user.id;
                loadConversationMessages();
            }

            @Override
            public void onError(Throwable requestError) {
                loading.postValue(false);
                error.postValue(requestError);
            }
        });
    }

    public void loadMessagesIfNeeded(String requestedConversationId) {
        if (!requestStarted) {
            loadMessages(requestedConversationId);
        }
    }

    public void sendMessage(String text) {
        if (sending.getValue() != null && sending.getValue()) {
            return;
        }
        if (!text.equals(pendingText)) {
            pendingText = text;
            pendingClientId = UUID.randomUUID().toString();
        }
        sending.setValue(true);
        sendError.setValue(null);

        conversationRepository.sendMessage(
                conversationId,
                pendingClientId,
                text,
                new ConversationRepository.MessageCallback() {
                    @Override
                    public void onSuccess(MessageDto message) {
                        sending.postValue(false);
                        if (currentUserId == null) {
                            currentUserId = message.senderId;
                        }
                        if (text.equals(pendingText)) {
                            pendingClientId = null;
                            pendingText = null;
                        }
                        addMessage(message);
                        sentMessage.postValue(message);
                    }

                    @Override
                    public void onError(Throwable requestError) {
                        sending.postValue(false);
                        sendError.postValue(requestError);
                    }
                }
        );
    }

    public void sendMediaMessage(Uri uri, String messageType) {
        if (sending.getValue() != null && sending.getValue()) {
            return;
        }
        if (uri == null
                || (!"IMAGE".equals(messageType) && !"FILE".equals(messageType))) {
            sendError.setValue(new IllegalArgumentException("Invalid media selection."));
            return;
        }

        sending.setValue(true);
        sendError.setValue(null);
        mediaPreparationExecutor.execute(() -> {
            MediaUploadFile mediaFile;
            try {
                mediaFile = MediaUploadFile.from(
                        getApplication().getContentResolver(),
                        uri
                );
            } catch (IOException | IllegalArgumentException | SecurityException error) {
                sending.postValue(false);
                sendError.postValue(error);
                return;
            }

            conversationRepository.sendMediaMessage(
                    conversationId,
                    UUID.randomUUID().toString(),
                    messageType,
                    mediaFile,
                    new ConversationRepository.MessageCallback() {
                        @Override
                        public void onSuccess(MessageDto message) {
                            sending.postValue(false);
                            if (currentUserId == null) {
                                currentUserId = message.senderId;
                            }
                            addMessage(message);
                        }

                        @Override
                        public void onError(Throwable requestError) {
                            sending.postValue(false);
                            sendError.postValue(requestError);
                        }
                    }
            );
        });
    }

    private void loadConversationMessages() {
        conversationRepository.getMessages(
                conversationId,
                new ConversationRepository.MessagesCallback() {
                    @Override
                    public void onSuccess(List<MessageDto> result) {
                        List<MessageDto> chronological = mergeMessages(
                                messages.getValue(),
                                result
                        );
                        loading.postValue(false);
                        messages.postValue(chronological);
                    }

                    @Override
                    public void onError(Throwable requestError) {
                        loading.postValue(false);
                        error.postValue(requestError);
                    }
                }
        );
    }

    private void refreshMessagesAfterReconnect() {
        if (conversationId == null) {
            return;
        }
        if (currentUserId == null) {
            loadMessages(conversationId);
            return;
        }
        conversationRepository.getMessages(
                conversationId,
                new ConversationRepository.MessagesCallback() {
                    @Override
                    public void onSuccess(List<MessageDto> result) {
                        messages.postValue(mergeMessages(messages.getValue(), result));
                    }

                    @Override
                    public void onError(Throwable requestError) {
                        realtimeError.postValue(requestError);
                    }
                }
        );
    }

    private void addMessage(MessageDto message) {
        messages.postValue(mergeMessages(
                messages.getValue(),
                Collections.singletonList(message)
        ));
    }

    private static List<MessageDto> mergeMessages(
            List<MessageDto> existing,
            List<MessageDto> incoming
    ) {
        Map<String, MessageDto> uniqueMessages = new LinkedHashMap<>();
        if (existing != null) {
            for (MessageDto message : existing) {
                if (message.id != null) {
                    uniqueMessages.put(message.id, message);
                }
            }
        }
        for (MessageDto message : incoming) {
            if (message.id != null) {
                uniqueMessages.put(message.id, message);
            }
        }

        List<MessageDto> chronological = new ArrayList<>(uniqueMessages.values());
        chronological.sort(Comparator
                .comparingLong((MessageDto message) -> message.serverTimeMs)
                .thenComparing(message -> message.id));
        return chronological;
    }

    @Override
    protected void onCleared() {
        mediaPreparationExecutor.shutdownNow();
        if (webSocketClient != null) {
            webSocketClient.dispose();
            webSocketClient = null;
        }
        super.onCleared();
    }
}
