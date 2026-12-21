package vn.edu.course.chat.ui.inbox;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.List;

import vn.edu.course.chat.ChatApp;
import vn.edu.course.chat.data.remote.dto.ConversationListItemDto;
import vn.edu.course.chat.data.repository.ConversationRepository;

public class InboxViewModel extends AndroidViewModel {
    private final ConversationRepository conversationRepository;
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<List<ConversationListItemDto>> conversations =
            new MutableLiveData<>();
    private final MutableLiveData<Throwable> error = new MutableLiveData<>();
    private boolean requestStarted;

    public InboxViewModel(@NonNull Application application) {
        super(application);
        conversationRepository = ((ChatApp) application).getConversationRepository();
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

    public void loadConversationsIfNeeded() {
        if (!requestStarted) {
            loadConversations();
        }
    }

    public void loadConversations() {
        requestStarted = true;
        loading.setValue(true);
        error.setValue(null);

        conversationRepository.getConversations(
                new ConversationRepository.ConversationsCallback() {
                    @Override
                    public void onSuccess(List<ConversationListItemDto> result) {
                        loading.postValue(false);
                        conversations.postValue(result);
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
