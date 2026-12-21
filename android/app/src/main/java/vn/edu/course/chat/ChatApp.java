package vn.edu.course.chat;

import android.app.Application;

import vn.edu.course.chat.data.remote.ApiClient;
import vn.edu.course.chat.data.remote.ApiService;
import vn.edu.course.chat.data.repository.AuthRepository;
import vn.edu.course.chat.session.TokenStore;

public class ChatApp extends Application {
    private ApiService apiService;
    private AuthRepository authRepository;

    @Override
    public void onCreate() {
        super.onCreate();
        TokenStore tokenStore = new TokenStore(this);
        apiService = ApiClient.create(BuildConfig.BASE_URL, tokenStore);
        authRepository = new AuthRepository(apiService, tokenStore);
    }

    public ApiService getApiService() {
        return apiService;
    }

    public AuthRepository getAuthRepository() {
        return authRepository;
    }
}
