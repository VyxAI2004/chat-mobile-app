package vn.edu.course.chat.ui.auth;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import vn.edu.course.chat.ChatApp;
import vn.edu.course.chat.data.remote.dto.AuthResponseDto;
import vn.edu.course.chat.data.repository.AuthRepository;

public class AuthViewModel extends AndroidViewModel {
    private final AuthRepository authRepository;
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<AuthResponseDto> loginResult = new MutableLiveData<>();
    private final MutableLiveData<Throwable> loginError = new MutableLiveData<>();

    public AuthViewModel(@NonNull Application application) {
        super(application);
        authRepository = ((ChatApp) application).getAuthRepository();
    }

    public LiveData<Boolean> getLoading() {
        return loading;
    }

    public LiveData<AuthResponseDto> getLoginResult() {
        return loginResult;
    }

    public LiveData<Throwable> getLoginError() {
        return loginError;
    }

    public void login(String phone, String password) {
        loading.setValue(true);
        loginResult.setValue(null);
        loginError.setValue(null);

        authRepository.login(phone, password, new AuthRepository.LoginCallback() {
            @Override
            public void onSuccess(AuthResponseDto response) {
                ((ChatApp) getApplication()).setAccessToken(response.accessToken);
                loading.postValue(false);
                loginResult.postValue(response);
            }

            @Override
            public void onError(Throwable error) {
                loading.postValue(false);
                loginError.postValue(error);
            }
        });
    }
}
