package vn.edu.course.chat.ui.chat;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.Collections;
import java.util.List;

import vn.edu.course.chat.ChatApp;
import vn.edu.course.chat.data.remote.dto.MessageDto;
import vn.edu.course.chat.data.repository.ConversationRepository;

public class ChatInfoViewModel extends AndroidViewModel {
    private final ConversationRepository conversationRepository;
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<List<MessageDto>> messages =
            new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<Throwable> error = new MutableLiveData<>();
    private final MutableLiveData<Boolean> searchExpanded = new MutableLiveData<>(false);
    private String searchQuery = "";
    private boolean requestStarted;

    public ChatInfoViewModel(@NonNull Application application) {
        super(application);
        conversationRepository = ((ChatApp) application).getConversationRepository();
    }

    public LiveData<Boolean> getLoading() {
        return loading;
    }

    public LiveData<List<MessageDto>> getMessages() {
        return messages;
    }

    public LiveData<Throwable> getError() {
        return error;
    }

    public LiveData<Boolean> getSearchExpanded() {
        return searchExpanded;
    }

    public String getSearchQuery() {
        return searchQuery;
    }

    public void setSearchQuery(String query) {
        searchQuery = query == null ? "" : query;
    }

    public void setSearchExpanded(boolean expanded) {
        searchExpanded.setValue(expanded);
    }

    public void loadMessagesIfNeeded(String conversationId) {
        if (!requestStarted) {
            loadMessages(conversationId);
        }
    }

    public void loadMessages(String conversationId) {
        if (conversationId == null || conversationId.trim().isEmpty()) {
            return;
        }
        requestStarted = true;
        loading.setValue(true);
        error.setValue(null);
        conversationRepository.getMessages(
                conversationId,
                new ConversationRepository.MessagesCallback() {
                    @Override
                    public void onSuccess(List<MessageDto> result) {
                        loading.postValue(false);
                        messages.postValue(result);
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
