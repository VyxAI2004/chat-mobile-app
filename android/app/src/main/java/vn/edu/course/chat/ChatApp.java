package vn.edu.course.chat;

import android.app.Application;

import vn.edu.course.chat.data.remote.ApiClient;
import vn.edu.course.chat.data.remote.ApiService;
import vn.edu.course.chat.data.repository.AuthRepository;

public class ChatApp extends Application {
    private ApiService apiService;
    private AuthRepository authRepository;
    private volatile String accessToken;

    @Override
    public void onCreate() {
        super.onCreate();
        apiService = ApiClient.create(BuildConfig.BASE_URL);
        authRepository = new AuthRepository(apiService);
    }

    public ApiService getApiService() {
        return apiService;
    }

    public AuthRepository getAuthRepository() {
        return authRepository;
    }

    public String getAccessToken() {
        return accessToken;
    }

    public void setAccessToken(String accessToken) {
        this.accessToken = accessToken;
    }
}
