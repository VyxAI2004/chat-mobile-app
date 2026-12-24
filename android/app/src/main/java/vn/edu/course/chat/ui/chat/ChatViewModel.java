package vn.edu.course.chat.ui.chat;

import android.app.Application;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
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
import vn.edu.course.chat.data.remote.dto.MarkReadResponseDto;
import vn.edu.course.chat.data.remote.dto.MessageDto;
import vn.edu.course.chat.data.remote.dto.ReceiptUpdatedEventDto;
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
    private final MutableLiveData<Throwable> readError = new MutableLiveData<>();
    private final MutableLiveData<Throwable> recallError = new MutableLiveData<>();
    private final MutableLiveData<ChatWebSocketClient.State> realtimeState =
            new MutableLiveData<>(ChatWebSocketClient.State.PAUSED);
    private final MutableLiveData<Throwable> realtimeError = new MutableLiveData<>();
    private final MutableLiveData<MessageDto> incomingMessageEvent = new MutableLiveData<>();
    private final ChatApp chatApp;
    private final ExecutorService mediaPreparationExecutor =
            Executors.newSingleThreadExecutor();
    private String conversationId;
    private String currentUserId;
    private String pendingClientId;
    private String pendingText;
    private String lastReadRequestedMessageId;
    private boolean groupConversation;
    private final List<ReceiptUpdatedEventDto> pendingReceiptUpdates = new ArrayList<>();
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
                            if (currentUserId == null || !currentUserId.equals(message.senderId)) {
                                incomingMessageEvent.setValue(message);
                            }
                        }
                    }

                    @Override
                    public void onMessageRecalled(MessageDto message) {
                        if (message != null && conversationId != null
                                && conversationId.equals(message.conversationId)) {
                            replaceRecalledMessage(message);
                        }
                    }

                    @Override
                    public void onReceiptUpdated(ReceiptUpdatedEventDto receipt) {
                        applyReceiptUpdate(receipt);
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

    public LiveData<MessageDto> getIncomingMessageEvent() {
        return incomingMessageEvent;
    }

    public void consumeIncomingMessageEvent() {
        incomingMessageEvent.setValue(null);
    }

    public LiveData<Throwable> getError() {
        return error;
    }

    public LiveData<Throwable> getSendError() {
        return sendError;
    }

    public LiveData<Throwable> getReadError() {
        return readError;
    }

    public void consumeReadError() {
        readError.setValue(null);
    }

    public LiveData<Throwable> getRecallError() {
        return recallError;
    }

    public void consumeRecallError() {
        recallError.setValue(null);
    }

    public void recallMessage(String messageId) {
        if (conversationId == null || messageId == null || messageId.trim().isEmpty()) {
            return;
        }
        conversationRepository.recallMessage(
                conversationId,
                messageId,
                new ConversationRepository.MessageCallback() {
                    @Override
                    public void onSuccess(MessageDto message) {
                        recallError.postValue(null);
                        replaceRecalledMessage(message);
                    }

                    @Override
                    public void onError(Throwable requestError) {
                        recallError.postValue(requestError);
                    }
                }
        );
    }

    private void replaceRecalledMessage(MessageDto recalled) {
        if (recalled == null || recalled.id == null) {
            return;
        }
        List<MessageDto> current = messages.getValue();
        if (current == null || current.isEmpty()) {
            return;
        }
        List<MessageDto> updated = new ArrayList<>(current.size());
        boolean changed = false;
        for (MessageDto item : current) {
            if (recalled.id.equals(item.id)) {
                updated.add(recalled);
                changed = true;
            } else {
                updated.add(item);
            }
        }
        if (changed) {
            messages.postValue(updated);
        }
    }

    public LiveData<ChatWebSocketClient.State> getRealtimeState() {
        return realtimeState;
    }

    public String getCurrentUserId() {
        return currentUserId;
    }

    public void setGroupConversation(boolean groupConversation) {
        this.groupConversation = groupConversation;
    }

    public void loadMessages(String requestedConversationId) {
        conversationId = requestedConversationId;
        requestStarted = true;
        lastReadRequestedMessageId = null;
        loading.setValue(true);
        error.setValue(null);

        conversationRepository.getCurrentUser(new ConversationRepository.UserCallback() {
            @Override
            public void onSuccess(UserDto user) {
                currentUserId = user.id;
                applyPendingReceiptUpdates();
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

    public void refreshMessagesIfLoaded() {
        if (requestStarted && conversationId != null && currentUserId != null) {
            refreshMessagesAfterReconnect();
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

    public void sendAudioMessage(File audioFile, long durationMs) {
        if (sending.getValue() != null && sending.getValue()) {
            return;
        }
        if (audioFile == null || !audioFile.isFile()) {
            sendError.setValue(new IllegalArgumentException("Audio recording is missing."));
            return;
        }
        sending.setValue(true);
        sendError.setValue(null);
        mediaPreparationExecutor.execute(() -> {
            MediaUploadFile mediaFile;
            try {
                mediaFile = MediaUploadFile.fromFile(audioFile, "audio/mp4");
            } catch (IOException | IllegalArgumentException error) {
                sending.postValue(false);
                sendError.postValue(error);
                return;
            }
            conversationRepository.sendMediaMessage(
                    conversationId,
                    UUID.randomUUID().toString(),
                    "AUDIO",
                    mediaFile,
                    Math.max(0L, durationMs),
                    new ConversationRepository.MessageCallback() {
                        @Override
                        public void onSuccess(MessageDto message) {
                            audioFile.delete();
                            sending.postValue(false);
                            if (currentUserId == null) {
                                currentUserId = message.senderId;
                            }
                            addMessage(message);
                        }

                        @Override
                        public void onError(Throwable requestError) {
                            audioFile.delete();
                            sending.postValue(false);
                            sendError.postValue(requestError);
                        }
                    }
            );
        });
    }

    public void sendLocationMessage(double latitude, double longitude) {
        if (sending.getValue() != null && sending.getValue()) {
            return;
        }
        sending.setValue(true);
        sendError.setValue(null);
        conversationRepository.sendLocationMessage(
                conversationId,
                UUID.randomUUID().toString(),
                latitude,
                longitude,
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
                        applyPendingReceiptUpdates(chronological);
                        loading.postValue(false);
                        messages.postValue(chronological);
                        markLatestMessageRead(chronological);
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
                        List<MessageDto> chronological = mergeMessages(
                                messages.getValue(),
                                result
                        );
                        applyPendingReceiptUpdates(chronological);
                        messages.postValue(chronological);
                        markLatestMessageRead(chronological);
                    }

                    @Override
                    public void onError(Throwable requestError) {
                        realtimeError.postValue(requestError);
                    }
                }
        );
    }

    private void addMessage(MessageDto message) {
        List<MessageDto> merged = mergeMessages(
                messages.getValue(),
                Collections.singletonList(message)
        );
        applyPendingReceiptUpdates(merged);
        messages.postValue(merged);
        markLatestMessageRead(merged);
    }

    private void markLatestMessageRead(List<MessageDto> currentMessages) {
        if (!chatApp.getAppPreferences().isReadReceiptsEnabled()) {
            return;
        }
        if (currentMessages == null || currentMessages.isEmpty() || currentUserId == null) {
            return;
        }
        MessageDto latestMessage = null;
        for (int index = currentMessages.size() - 1; index >= 0; index--) {
            MessageDto candidate = currentMessages.get(index);
            if (!currentUserId.equals(candidate.senderId)) {
                latestMessage = candidate;
                break;
            }
        }
        if (latestMessage == null) {
            return;
        }
        if (latestMessage.id == null
                || latestMessage.id.equals(lastReadRequestedMessageId)) {
            return;
        }
        String lastReadMessageId = latestMessage.id;
        lastReadRequestedMessageId = lastReadMessageId;
        conversationRepository.markConversationRead(
                conversationId,
                lastReadMessageId,
                new ConversationRepository.ReadReceiptCallback() {
                    @Override
                    public void onSuccess(MarkReadResponseDto receipt) {
                        readError.postValue(null);
                    }

                    @Override
                    public void onError(Throwable requestError) {
                        if (lastReadMessageId.equals(lastReadRequestedMessageId)) {
                            lastReadRequestedMessageId = null;
                        }
                        readError.postValue(requestError);
                    }
                }
        );
    }

    private void applyReceiptUpdate(ReceiptUpdatedEventDto receipt) {
        if (groupConversation
                || conversationId == null
                || !conversationId.equals(receipt.conversationId)) {
            return;
        }
        if (currentUserId == null || messages.getValue() == null) {
            pendingReceiptUpdates.add(receipt);
            return;
        }
        List<MessageDto> updated = new ArrayList<>(messages.getValue());
        if (applyReceiptUpdate(receipt, updated)) {
            messages.postValue(updated);
        }
    }

    private void applyPendingReceiptUpdates() {
        List<MessageDto> currentMessages = messages.getValue();
        if (currentMessages == null || currentMessages.isEmpty()) {
            return;
        }
        List<MessageDto> updated = new ArrayList<>(currentMessages);
        if (applyPendingReceiptUpdates(updated)) {
            messages.postValue(updated);
        }
    }

    private boolean applyPendingReceiptUpdates(List<MessageDto> currentMessages) {
        if (groupConversation) {
            pendingReceiptUpdates.clear();
            return false;
        }
        if (currentUserId == null) {
            return false;
        }
        boolean handled = false;
        Iterator<ReceiptUpdatedEventDto> receipts = pendingReceiptUpdates.iterator();
        while (receipts.hasNext()) {
            boolean receiptHandled = applyReceiptUpdate(receipts.next(), currentMessages);
            receipts.remove();
            if (receiptHandled) {
                handled = true;
            }
        }
        return handled;
    }

    private boolean applyReceiptUpdate(
            ReceiptUpdatedEventDto receipt,
            List<MessageDto> currentMessages
    ) {
        if (currentUserId.equals(receipt.userId)) {
            return true;
        }
        MessageDto boundary = null;
        for (MessageDto message : currentMessages) {
            if (receipt.messageId.equals(message.id)) {
                boundary = message;
                break;
            }
        }
        if (boundary == null) {
            return false;
        }

        for (MessageDto message : currentMessages) {
            if (!currentUserId.equals(message.senderId)) {
                continue;
            }
            boolean atOrBeforeBoundary = message.serverTimeMs < boundary.serverTimeMs
                    || message.serverTimeMs == boundary.serverTimeMs
                    && message.id.compareTo(boundary.id) <= 0;
            if (atOrBeforeBoundary && !message.readByPeer) {
                message.readByPeer = true;
            }
        }
        return true;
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
