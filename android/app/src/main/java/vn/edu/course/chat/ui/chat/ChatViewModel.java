package vn.edu.course.chat.ui.chat;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import vn.edu.course.chat.ChatApp;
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
    private String conversationId;
    private String currentUserId;
    private String pendingClientId;
    private String pendingText;
    private boolean requestStarted;

    public ChatViewModel(@NonNull Application application) {
        super(application);
        conversationRepository = ((ChatApp) application).getConversationRepository();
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

    public LiveData<Throwable> getError() {
        return error;
    }

    public LiveData<Throwable> getSendError() {
        return sendError;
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
                        List<MessageDto> updated = new ArrayList<>(
                                messages.getValue() == null
                                        ? Collections.emptyList()
                                        : messages.getValue()
                        );
                        updated.add(message);
                        messages.postValue(updated);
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

    private void loadConversationMessages() {
        conversationRepository.getMessages(
                conversationId,
                new ConversationRepository.MessagesCallback() {
                    @Override
                    public void onSuccess(List<MessageDto> result) {
                        List<MessageDto> chronological = new ArrayList<>(result);
                        Collections.reverse(chronological);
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
}
