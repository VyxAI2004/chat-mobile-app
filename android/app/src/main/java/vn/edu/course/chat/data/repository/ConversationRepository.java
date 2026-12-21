package vn.edu.course.chat.data.repository;

import java.util.List;
import java.util.Objects;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.HttpException;
import retrofit2.Response;
import vn.edu.course.chat.data.remote.ApiService;
import vn.edu.course.chat.data.remote.dto.ConversationListItemDto;

public final class ConversationRepository {
    private final ApiService apiService;

    public ConversationRepository(ApiService apiService) {
        this.apiService = Objects.requireNonNull(apiService, "apiService");
    }

    public void getConversations(ConversationsCallback callback) {
        Objects.requireNonNull(callback, "callback");
        apiService.getConversations().enqueue(new Callback<List<ConversationListItemDto>>() {
            @Override
            public void onResponse(
                    Call<List<ConversationListItemDto>> call,
                    Response<List<ConversationListItemDto>> response
            ) {
                if (!response.isSuccessful()) {
                    callback.onError(new HttpException(response));
                    return;
                }

                List<ConversationListItemDto> conversations = response.body();
                if (conversations == null) {
                    callback.onError(
                            new IllegalStateException("Conversation response body is missing.")
                    );
                    return;
                }
                callback.onSuccess(conversations);
            }

            @Override
            public void onFailure(
                    Call<List<ConversationListItemDto>> call,
                    Throwable error
            ) {
                callback.onError(error);
            }
        });
    }

    public interface ConversationsCallback {
        void onSuccess(List<ConversationListItemDto> conversations);

        void onError(Throwable error);
    }
}
