package vn.edu.course.chat.ui.profile;

import android.app.Application;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import vn.edu.course.chat.ChatApp;
import vn.edu.course.chat.data.remote.MediaUploadFile;
import vn.edu.course.chat.data.remote.dto.MediaUploadResponseDto;
import vn.edu.course.chat.data.remote.dto.UserDto;
import vn.edu.course.chat.data.repository.ConversationRepository;

public class UserProfileViewModel extends AndroidViewModel {
    private final ConversationRepository conversationRepository;
    private final ExecutorService uploadExecutor = Executors.newSingleThreadExecutor();
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> saving = new MutableLiveData<>(false);
    private final MutableLiveData<UserDto> profile = new MutableLiveData<>();
    private final MutableLiveData<Throwable> loadError = new MutableLiveData<>();
    private final MutableLiveData<Throwable> saveError = new MutableLiveData<>();
    private final MutableLiveData<Boolean> saveCompleted = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> editFormVisible = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> changingPassword = new MutableLiveData<>(false);
    private final MutableLiveData<Throwable> passwordChangeError = new MutableLiveData<>();
    private final MutableLiveData<Boolean> passwordChanged = new MutableLiveData<>(false);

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

    public LiveData<Boolean> getChangingPassword() {
        return changingPassword;
    }

    public LiveData<Throwable> getPasswordChangeError() {
        return passwordChangeError;
    }

    public LiveData<Boolean> getPasswordChanged() {
        return passwordChanged;
    }

    public void consumePasswordChangeError() {
        passwordChangeError.setValue(null);
    }

    public void consumePasswordChanged() {
        passwordChanged.setValue(false);
    }

    public void changePassword(String currentPassword, String newPassword) {
        if (Boolean.TRUE.equals(changingPassword.getValue())) {
            return;
        }
        changingPassword.setValue(true);
        passwordChangeError.setValue(null);
        passwordChanged.setValue(false);
        conversationRepository.changePassword(
                currentPassword,
                newPassword,
                new ConversationRepository.ActionCallback() {
                    @Override
                    public void onSuccess() {
                        changingPassword.postValue(false);
                        passwordChanged.postValue(true);
                    }

                    @Override
                    public void onError(Throwable error) {
                        changingPassword.postValue(false);
                        passwordChangeError.postValue(error);
                    }
                }
        );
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

    public void saveProfile(String displayName, String statusText, String avatarUrl) {
        if (Boolean.TRUE.equals(saving.getValue())) {
            return;
        }
        saving.setValue(true);
        saveError.setValue(null);
        saveCompleted.setValue(false);

        String normalizedAvatar = avatarUrl == null ? "" : avatarUrl.trim();
        conversationRepository.updateCurrentUser(
                displayName,
                statusText,
                normalizedAvatar.isEmpty() ? null : normalizedAvatar,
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

    public void uploadAvatarImage(Uri uri) {
        if (uri == null || Boolean.TRUE.equals(saving.getValue())) {
            return;
        }
        UserDto current = profile.getValue();
        if (current == null) {
            return;
        }
        saving.setValue(true);
        saveError.setValue(null);
        saveCompleted.setValue(false);

        uploadExecutor.execute(() -> {
            MediaUploadFile mediaFile;
            try {
                mediaFile = MediaUploadFile.from(
                        getApplication().getContentResolver(),
                        uri
                );
            } catch (IOException | IllegalArgumentException | SecurityException error) {
                saving.postValue(false);
                saveError.postValue(error);
                return;
            }
            conversationRepository.uploadMedia(
                    mediaFile,
                    new ConversationRepository.MediaUploadCallback() {
                        @Override
                        public void onSuccess(MediaUploadResponseDto uploaded) {
                            conversationRepository.updateCurrentUser(
                                    current.displayName,
                                    current.statusText,
                                    uploaded.url,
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

                        @Override
                        public void onError(Throwable error) {
                            saving.postValue(false);
                            saveError.postValue(error);
                        }
                    }
            );
        });
    }

    @Override
    protected void onCleared() {
        uploadExecutor.shutdownNow();
        super.onCleared();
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
