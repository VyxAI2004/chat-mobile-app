package vn.edu.course.chat;

import android.app.Application;

import java.io.IOException;
import java.security.GeneralSecurityException;

import vn.edu.course.chat.data.remote.ApiClient;
import vn.edu.course.chat.data.remote.ApiService;
import vn.edu.course.chat.data.repository.AuthRepository;
import vn.edu.course.chat.data.repository.ConversationRepository;
import vn.edu.course.chat.session.AppPreferences;
import vn.edu.course.chat.session.TokenStore;
import vn.edu.course.chat.ui.AvatarLoader;
import vn.edu.course.chat.ui.call.CallManager;

public class ChatApp extends Application {
    private ApiService apiService;
    private AuthRepository authRepository;
    private ConversationRepository conversationRepository;
    private TokenStore tokenStore;
    private AppPreferences appPreferences;
    private AvatarLoader avatarLoader;
    private CallManager callManager;

    @Override
    public void onCreate() {
        super.onCreate();
        appPreferences = new AppPreferences(this);
        appPreferences.applySavedSettings();
        tokenStore = new TokenStore(this);
        apiService = ApiClient.create(BuildConfig.BASE_URL, tokenStore);
        authRepository = new AuthRepository(apiService, tokenStore);
        conversationRepository = new ConversationRepository(apiService);
        avatarLoader = new AvatarLoader(this, apiService);
        callManager = new CallManager(this, tokenStore, conversationRepository);
    }

    public ApiService getApiService() {
        return apiService;
    }

    public AuthRepository getAuthRepository() {
        return authRepository;
    }

    public ConversationRepository getConversationRepository() {
        return conversationRepository;
    }

    public TokenStore getTokenStore() {
        return tokenStore;
    }

    public AppPreferences getAppPreferences() {
        return appPreferences;
    }

    public AvatarLoader getAvatarLoader() {
        return avatarLoader;
    }

    public CallManager getCallManager() {
        return callManager;
    }

    public boolean hasStoredSession() throws GeneralSecurityException, IOException {
        return tokenStore.getAccessToken() != null;
    }
}
