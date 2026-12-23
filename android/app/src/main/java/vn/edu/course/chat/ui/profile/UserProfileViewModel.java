package vn.edu.course.chat.ui.profile;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import vn.edu.course.chat.ChatApp;
import vn.edu.course.chat.data.remote.dto.UserDto;
import vn.edu.course.chat.data.repository.ConversationRepository;

public class UserProfileViewModel extends AndroidViewModel {
    private final ConversationRepository conversationRepository;
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> saving = new MutableLiveData<>(false);
    private final MutableLiveData<UserDto> profile = new MutableLiveData<>();
    private final MutableLiveData<Throwable> loadError = new MutableLiveData<>();
    private final MutableLiveData<Throwable> saveError = new MutableLiveData<>();
    private final MutableLiveData<Boolean> saveCompleted = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> editFormVisible = new MutableLiveData<>(false);

    public UserProfileViewModel(@NonNull Application application) {
        super(application);
        conversationRepository = ((ChatApp) application).getConversationRepository();
    }

    public LiveData<Boolean> getLoading() {
        return loading;
    }

    public LiveData<Boolean> getSaving() {
        return saving;
    }

    public LiveData<UserDto> getProfile() {
        return profile;
    }

    public LiveData<Throwable> getLoadError() {
        return loadError;
    }

    public LiveData<Throwable> getSaveError() {
        return saveError;
    }

    public LiveData<Boolean> getSaveCompleted() {
        return saveCompleted;
    }

    public LiveData<Boolean> getEditFormVisible() {
        return editFormVisible;
    }

    public void toggleEditFormVisible() {
        boolean current = Boolean.TRUE.equals(editFormVisible.getValue());
        editFormVisible.setValue(!current);
    }

    public void setEditFormVisible(boolean visible) {
        editFormVisible.setValue(visible);
    }

    public void loadProfile() {
        if (profile.getValue() == null) {
            requestProfile();
        }
    }

    public void retryLoadProfile() {
        requestProfile();
    }

    public void saveProfile(String displayName, String statusText) {
        if (Boolean.TRUE.equals(saving.getValue())) {
            return;
        }
        saving.setValue(true);
        saveError.setValue(null);
        saveCompleted.setValue(false);

        conversationRepository.updateCurrentUser(
                displayName,
                statusText,
                new ConversationRepository.UserCallback() {
                    @Override
                    public void onSuccess(UserDto user) {
                        saving.postValue(false);
                        profile.postValue(user);
                        saveCompleted.postValue(true);
                    }

                    @Override
                    public void onError(Throwable error) {
                        saving.postValue(false);
                        saveError.postValue(error);
                    }
                }
        );
    }

    public void consumeSaveError() {
        saveError.setValue(null);
    }

    public void consumeSaveCompleted() {
        saveCompleted.setValue(false);
    }

    private void requestProfile() {
        if (Boolean.TRUE.equals(loading.getValue())) {
            return;
        }
        loading.setValue(true);
        loadError.setValue(null);
        conversationRepository.getCurrentUser(new ConversationRepository.UserCallback() {
            @Override
            public void onSuccess(UserDto user) {
                loading.postValue(false);
                profile.postValue(user);
            }

            @Override
            public void onError(Throwable error) {
                loading.postValue(false);
                loadError.postValue(error);
            }
        });
    }
}
