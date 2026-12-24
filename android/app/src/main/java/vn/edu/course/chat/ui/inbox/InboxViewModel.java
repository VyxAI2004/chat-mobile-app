package vn.edu.course.chat.ui.inbox;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.List;

import vn.edu.course.chat.BuildConfig;
import vn.edu.course.chat.ChatApp;
import vn.edu.course.chat.data.remote.ChatWebSocketClient;
import vn.edu.course.chat.data.remote.dto.ConversationListItemDto;
import vn.edu.course.chat.data.remote.dto.MessageDto;
import vn.edu.course.chat.data.remote.dto.ReceiptUpdatedEventDto;
import vn.edu.course.chat.data.remote.dto.UserDto;
import vn.edu.course.chat.data.repository.ConversationRepository;

public class InboxViewModel extends AndroidViewModel {
    private final ConversationRepository conversationRepository;
    private final ChatApp chatApp;
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<List<ConversationListItemDto>> conversations =
            new MutableLiveData<>();
    private final MutableLiveData<Throwable> error = new MutableLiveData<>();
    private final MutableLiveData<Throwable> realtimeError = new MutableLiveData<>();
    private final MutableLiveData<MessageDto> incomingMessageEvent = new MutableLiveData<>();
    private final MutableLiveData<UserDto> currentUser = new MutableLiveData<>();
    private final MutableLiveData<Throwable> profileError = new MutableLiveData<>();
    private final MutableLiveData<Throwable> deleteGroupError = new MutableLiveData<>();
    private final MutableLiveData<Integer> deleteGroupSuccessRes = new MutableLiveData<>();
    private boolean requestStarted;
    private boolean profileRequestStarted;
    private boolean refreshInFlight;
    private boolean refreshPending;
    private String searchQuery = "";
    private int filterMode = InboxFilter.MODE_ALL;
    private ChatWebSocketClient webSocketClient;

    public InboxViewModel(@NonNull Application application) {
        super(application);
        chatApp = (ChatApp) application;
        conversationRepository = chatApp.getConversationRepository();
    }

    public LiveData<Boolean> getLoading() {
        return loading;
    }

    public LiveData<List<ConversationListItemDto>> getConversations() {
        return conversations;
    }

    public LiveData<Throwable> getError() {
        return error;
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

    public LiveData<UserDto> getCurrentUser() {
        return currentUser;
    }

    public LiveData<Throwable> getProfileError() {
        return profileError;
    }

    public void consumeProfileError() {
        profileError.setValue(null);
    }

    public LiveData<Throwable> getDeleteGroupError() {
        return deleteGroupError;
    }

    public void consumeDeleteGroupError() {
        deleteGroupError.setValue(null);
    }

    public LiveData<Integer> getDeleteGroupSuccessRes() {
        return deleteGroupSuccessRes;
    }

    public void consumeDeleteGroupSuccess() {
        deleteGroupSuccessRes.setValue(null);
    }

    public void deleteGroup(String conversationId, int successMessageRes) {
        if (conversationId == null || conversationId.trim().isEmpty()) {
            return;
        }
        conversationRepository.deleteConversation(
                conversationId,
                new ConversationRepository.ActionCallback() {
                    @Override
                    public void onSuccess() {
                        deleteGroupSuccessRes.postValue(successMessageRes);
                        refreshConversations(false);
                    }

                    @Override
                    public void onError(Throwable requestError) {
                        deleteGroupError.postValue(requestError);
                    }
                }
        );
    }

    public String getSearchQuery() {
        return searchQuery;
    }

    public void setSearchQuery(String query) {
        searchQuery = query == null ? "" : query;
    }

    public int getFilterMode() {
        return filterMode;
    }

    public void setFilterMode(int mode) {
        filterMode = mode;
    }

    public void loadCurrentUserIfNeeded() {
        if (profileRequestStarted) {
            return;
        }
        profileRequestStarted = true;
        conversationRepository.getCurrentUser(new ConversationRepository.UserCallback() {
            @Override
            public void onSuccess(UserDto user) {
                currentUser.postValue(user);
            }

            @Override
            public void onError(Throwable requestError) {
                profileError.postValue(requestError);
            }
        });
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
                    }

                    @Override
                    public void onMessage(MessageDto message) {
                        incomingMessageEvent.setValue(message);
                        refreshConversations(false);
                    }

                    @Override
                    public void onReceiptUpdated(ReceiptUpdatedEventDto receipt) {
                    }

                    @Override
                    public void onReconnected() {
                        refreshConversations(false);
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

    public void loadConversationsIfNeeded() {
        if (!requestStarted) {
            loadConversations();
        }
    }

    public void loadConversations() {
        refreshConversations(true);
    }

    private void refreshConversations(boolean showLoading) {
        requestStarted = true;
        if (refreshInFlight) {
            refreshPending = true;
            if (showLoading) {
                loading.setValue(true);
            }
            return;
        }

        refreshInFlight = true;
        if (showLoading) {
            loading.setValue(true);
        }
        error.setValue(null);
        conversationRepository.getConversations(
                new ConversationRepository.ConversationsCallback() {
                    @Override
                    public void onSuccess(List<ConversationListItemDto> result) {
                        refreshInFlight = false;
                        loading.postValue(false);
                        conversations.postValue(result);
                        refreshIfPending();
                    }

                    @Override
                    public void onError(Throwable requestError) {
                        refreshInFlight = false;
                        loading.postValue(false);
                        List<ConversationListItemDto> currentConversations =
                                conversations.getValue();
                        if (!showLoading
                                && currentConversations != null
                                && !currentConversations.isEmpty()) {
                            realtimeError.postValue(requestError);
                        } else {
                            error.postValue(requestError);
                        }
                        refreshIfPending();
                    }
                }
        );
    }

    private void refreshIfPending() {
        if (!refreshPending) {
            return;
        }
        refreshPending = false;
        refreshConversations(false);
    }

    @Override
    protected void onCleared() {
        if (webSocketClient != null) {
            webSocketClient.dispose();
            webSocketClient = null;
        }
        super.onCleared();
    }
}
