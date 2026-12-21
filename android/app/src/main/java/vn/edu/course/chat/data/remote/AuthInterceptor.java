package vn.edu.course.chat.data.remote;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.Objects;

import okhttp3.Interceptor;
import okhttp3.Request;
import okhttp3.Response;
import vn.edu.course.chat.session.TokenStore;

public final class AuthInterceptor implements Interceptor {
    private final TokenStore tokenStore;

    public AuthInterceptor(TokenStore tokenStore) {
        this.tokenStore = Objects.requireNonNull(tokenStore, "tokenStore");
    }

    @Override
    public Response intercept(Chain chain) throws IOException {
        Request request = chain.request();
        String path = request.url().encodedPath();
        if ("/api/auth/login".equals(path) || "/api/auth/register".equals(path)) {
            return chain.proceed(request);
        }

        String accessToken;
        try {
            accessToken = tokenStore.getAccessToken();
        } catch (GeneralSecurityException error) {
            throw new IOException("Unable to read stored access token.", error);
        }

        if (accessToken != null) {
            request = request.newBuilder()
                    .header("Authorization", "Bearer " + accessToken)
                    .build();
        }
        return chain.proceed(request);
    }
}
