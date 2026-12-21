package vn.edu.course.chat.data.remote;

import java.util.Objects;

import okhttp3.OkHttpClient;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import vn.edu.course.chat.session.TokenStore;

public final class ApiClient {
    private ApiClient() {
    }

    public static ApiService create(String baseUrl, TokenStore tokenStore) {
        Objects.requireNonNull(baseUrl, "baseUrl");
        Objects.requireNonNull(tokenStore, "tokenStore");

        return new Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(new OkHttpClient.Builder()
                        .addInterceptor(new AuthInterceptor(tokenStore))
                        .build())
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(ApiService.class);
    }
}
