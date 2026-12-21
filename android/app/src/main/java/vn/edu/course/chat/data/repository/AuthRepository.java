package vn.edu.course.chat.data.repository;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.Objects;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.HttpException;
import retrofit2.Response;
import vn.edu.course.chat.data.remote.ApiService;
import vn.edu.course.chat.data.remote.dto.AuthResponseDto;
import vn.edu.course.chat.data.remote.dto.LoginRequestDto;
import vn.edu.course.chat.session.TokenStore;

public final class AuthRepository {
    private final ApiService apiService;
    private final TokenStore tokenStore;

    public AuthRepository(ApiService apiService, TokenStore tokenStore) {
        this.apiService = Objects.requireNonNull(apiService, "apiService");
        this.tokenStore = Objects.requireNonNull(tokenStore, "tokenStore");
    }

    public void login(String phone, String password, LoginCallback callback) {
        Objects.requireNonNull(callback, "callback");

        LoginRequestDto request = new LoginRequestDto(phone, password);
        apiService.login(request).enqueue(new Callback<AuthResponseDto>() {
            @Override
            public void onResponse(
                    Call<AuthResponseDto> call,
                    Response<AuthResponseDto> response
            ) {
                if (!response.isSuccessful()) {
                    callback.onError(new HttpException(response));
                    return;
                }

                AuthResponseDto authResponse = response.body();
                if (authResponse == null
                        || authResponse.accessToken == null
                        || authResponse.accessToken.trim().isEmpty()
                        || authResponse.user == null
                        || authResponse.user.displayName == null
                        || authResponse.user.displayName.trim().isEmpty()) {
                    callback.onError(
                            new IllegalStateException("Login response is missing required fields.")
                    );
                    return;
                }

                try {
                    tokenStore.saveAccessToken(authResponse.accessToken);
                } catch (GeneralSecurityException | IOException error) {
                    callback.onError(error);
                    return;
                }

                callback.onSuccess(authResponse);
            }

            @Override
            public void onFailure(Call<AuthResponseDto> call, Throwable error) {
                callback.onError(error);
            }
        });
    }

    public interface LoginCallback {
        void onSuccess(AuthResponseDto response);

        void onError(Throwable error);
    }
}
