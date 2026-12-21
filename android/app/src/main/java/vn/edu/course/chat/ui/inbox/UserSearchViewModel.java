package vn.edu.course.chat.ui.inbox;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.List;

import vn.edu.course.chat.ChatApp;
import vn.edu.course.chat.data.remote.dto.ConversationResponseDto;
import vn.edu.course.chat.data.remote.dto.UserDto;
import vn.edu.course.chat.data.repository.ConversationRepository;

public class UserSearchViewModel extends AndroidViewModel {
    private final ConversationRepository conversationRepository;
    private final MutableLiveData<Boolean> searching = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> creatingConversation = new MutableLiveData<>(false);
    private final MutableLiveData<List<UserDto>> users = new MutableLiveData<>();
    private final MutableLiveData<Throwable> searchError = new MutableLiveData<>();
    private final MutableLiveData<Throwable> createError = new MutableLiveData<>();
    private final MutableLiveData<OpenConversation> openConversation = new MutableLiveData<>();

    public UserSearchViewModel(@NonNull Application application) {
        super(application);
        conversationRepository = ((ChatApp) application).getConversationRepository();
    }

    public LiveData<Boolean> getSearching() {
        return searching;
    }

    public LiveData<Boolean> getCreatingConversation() {
        return creatingConversation;
    }

    public LiveData<List<UserDto>> getUsers() {
        return users;
    }

    public LiveData<Throwable> getSearchError() {
        return searchError;
    }

    public LiveData<Throwable> getCreateError() {
        return createError;
    }

    public LiveData<OpenConversation> getOpenConversation() {
        return openConversation;
    }

    public void searchUsers(String phonePrefix) {
        searching.setValue(true);
        searchError.setValue(null);
        users.setValue(null);

        conversationRepository.searchUsers(
                phonePrefix,
                new ConversationRepository.UserSearchCallback() {
                    @Override
                    public void onSuccess(List<UserDto> result) {
                        searching.postValue(false);
                        users.postValue(result);
                    }

                    @Override
                    public void onError(Throwable error) {
                        searching.postValue(false);
                        searchError.postValue(error);
                    }
                }
        );
    }

    public void openDirectConversation(UserDto user) {
        if (Boolean.TRUE.equals(creatingConversation.getValue())) {
            return;
        }
        creatingConversation.setValue(true);
        createError.setValue(null);

        conversationRepository.createDirectConversation(
                user.id,
                new ConversationRepository.DirectConversationCallback() {
                    @Override
                    public void onSuccess(ConversationResponseDto conversation) {
                        creatingConversation.postValue(false);
                        openConversation.postValue(
                                new OpenConversation(conversation.id, user.displayName)
                        );
                    }

                    @Override
                    public void onError(Throwable error) {
                        creatingConversation.postValue(false);
                        createError.postValue(error);
                    }
                }
        );
    }

    public void consumeOpenConversation() {
        openConversation.setValue(null);
    }

    public static final class OpenConversation {
        public final String conversationId;
        public final String title;

        OpenConversation(String conversationId, String title) {
            this.conversationId = conversationId;
            this.title = title;
        }
    }
}
