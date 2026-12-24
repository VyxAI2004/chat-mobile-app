package vn.edu.course.chat.data.repository;

import java.util.List;
import java.util.Objects;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.HttpException;
import retrofit2.Response;
import vn.edu.course.chat.data.remote.ApiService;
import vn.edu.course.chat.data.remote.MediaUploadFile;
import vn.edu.course.chat.data.remote.dto.AddGroupMembersRequestDto;
import vn.edu.course.chat.data.remote.dto.ChangePasswordRequestDto;
import vn.edu.course.chat.data.remote.dto.ConversationListItemDto;
import vn.edu.course.chat.data.remote.dto.ConversationMemberDto;
import vn.edu.course.chat.data.remote.dto.ConversationResponseDto;
import vn.edu.course.chat.data.remote.dto.CreateDirectConversationRequestDto;
import vn.edu.course.chat.data.remote.dto.CreateGroupConversationRequestDto;
import vn.edu.course.chat.data.remote.dto.CreateMessageRequestDto;
import vn.edu.course.chat.data.remote.dto.MarkReadRequestDto;
import vn.edu.course.chat.data.remote.dto.MarkReadResponseDto;
import vn.edu.course.chat.data.remote.dto.MediaUploadResponseDto;
import vn.edu.course.chat.data.remote.dto.MessageDto;
import vn.edu.course.chat.data.remote.dto.UpdateUserProfileRequestDto;
import vn.edu.course.chat.data.remote.dto.UserDto;

public final class ConversationRepository {
    private static final int USER_SEARCH_LIMIT = 20;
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

    public void searchUsers(String phonePrefix, UserSearchCallback callback) {
        Objects.requireNonNull(callback, "callback");
        apiService.searchUsers(phonePrefix, USER_SEARCH_LIMIT)
                .enqueue(new Callback<List<UserDto>>() {
                    @Override
                    public void onResponse(
                            Call<List<UserDto>> call,
                            Response<List<UserDto>> response
                    ) {
                        if (!response.isSuccessful()) {
                            callback.onError(new HttpException(response));
                            return;
                        }

                        List<UserDto> users = response.body();
                        if (users == null) {
                            callback.onError(
                                    new IllegalStateException("User search response is missing.")
                            );
                            return;
                        }
                        callback.onSuccess(users);
                    }

                    @Override
                    public void onFailure(Call<List<UserDto>> call, Throwable error) {
                        callback.onError(error);
                    }
                });
    }

    public void createDirectConversation(
            String peerUserId,
            ConversationCallback callback
    ) {
        Objects.requireNonNull(callback, "callback");
        CreateDirectConversationRequestDto request =
                new CreateDirectConversationRequestDto(peerUserId);
        apiService.createDirectConversation(request)
                .enqueue(new Callback<ConversationResponseDto>() {
                    @Override
                    public void onResponse(
                            Call<ConversationResponseDto> call,
                            Response<ConversationResponseDto> response
                    ) {
                        if (!response.isSuccessful()) {
                            callback.onError(new HttpException(response));
                            return;
                        }

                        ConversationResponseDto conversation = response.body();
                        if (conversation == null
                                || conversation.id == null
                                || conversation.id.trim().isEmpty()) {
                            callback.onError(
                                    new IllegalStateException(
                                            "Conversation response is incomplete."
                                    )
                            );
                            return;
                        }
                        callback.onSuccess(conversation);
                    }

                    @Override
                    public void onFailure(
                            Call<ConversationResponseDto> call,
                            Throwable error
                    ) {
                        callback.onError(error);
                    }
                });
    }

    public void getCurrentUser(UserCallback callback) {
        Objects.requireNonNull(callback, "callback");
        apiService.getCurrentUser().enqueue(new Callback<UserDto>() {
            @Override
            public void onResponse(Call<UserDto> call, Response<UserDto> response) {
                if (!response.isSuccessful()) {
                    callback.onError(new HttpException(response));
                    return;
                }

                UserDto user = response.body();
                if (user == null || user.id == null || user.id.trim().isEmpty()) {
                    callback.onError(
                            new IllegalStateException("Current user response is incomplete.")
                    );
                    return;
                }
                callback.onSuccess(user);
            }

            @Override
            public void onFailure(Call<UserDto> call, Throwable error) {
                callback.onError(error);
            }
        });
    }

    public void updateCurrentUser(
            String displayName,
            String statusText,
            UserCallback callback
    ) {
        updateCurrentUser(displayName, statusText, null, callback);
    }

    public void updateCurrentUser(
            String displayName,
            String statusText,
            String avatarUrl,
            UserCallback callback
    ) {
        Objects.requireNonNull(callback, "callback");
        UpdateUserProfileRequestDto request =
                new UpdateUserProfileRequestDto(displayName, statusText, avatarUrl);
        apiService.updateCurrentUser(request).enqueue(new Callback<UserDto>() {
            @Override
            public void onResponse(Call<UserDto> call, Response<UserDto> response) {
                if (!response.isSuccessful()) {
                    callback.onError(new HttpException(response));
                    return;
                }

                UserDto user = response.body();
                if (user == null || user.id == null || user.id.trim().isEmpty()) {
                    callback.onError(
                            new IllegalStateException("Updated user response is incomplete.")
                    );
                    return;
                }
                callback.onSuccess(user);
            }

            @Override
            public void onFailure(Call<UserDto> call, Throwable error) {
                callback.onError(error);
            }
        });
    }

    public void changePassword(
            String currentPassword,
            String newPassword,
            ActionCallback callback
    ) {
        Objects.requireNonNull(callback, "callback");
        ChangePasswordRequestDto request =
                new ChangePasswordRequestDto(currentPassword, newPassword);
        apiService.changePassword(request).enqueue(new Callback<Void>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                if (!response.isSuccessful()) {
                    callback.onError(new HttpException(response));
                    return;
                }
                callback.onSuccess();
            }

            @Override
            public void onFailure(Call<Void> call, Throwable error) {
                callback.onError(error);
            }
        });
    }

    public void getMessages(String conversationId, MessagesCallback callback) {
        Objects.requireNonNull(callback, "callback");
        apiService.getMessages(conversationId, 100).enqueue(
                new Callback<List<MessageDto>>() {
                    @Override
                    public void onResponse(
                            Call<List<MessageDto>> call,
                            Response<List<MessageDto>> response
                    ) {
                        if (!response.isSuccessful()) {
                            callback.onError(new HttpException(response));
                            return;
                        }

                        List<MessageDto> messages = response.body();
                        if (messages == null) {
                            callback.onError(
                                    new IllegalStateException("Message response body is missing.")
                            );
                            return;
                        }
                        callback.onSuccess(messages);
                    }

                    @Override
                    public void onFailure(
                            Call<List<MessageDto>> call,
                            Throwable error
                    ) {
                        callback.onError(error);
                    }
                }
        );
    }

    public void markConversationRead(
            String conversationId,
            String lastReadMessageId,
            ReadReceiptCallback callback
    ) {
        Objects.requireNonNull(callback, "callback");
        MarkReadRequestDto request = new MarkReadRequestDto(lastReadMessageId);
        apiService.markConversationRead(conversationId, request)
                .enqueue(new Callback<MarkReadResponseDto>() {
                    @Override
                    public void onResponse(
                            Call<MarkReadResponseDto> call,
                            Response<MarkReadResponseDto> response
                    ) {
                        if (!response.isSuccessful()) {
                            callback.onError(new HttpException(response));
                            return;
                        }

                        MarkReadResponseDto receipt = response.body();
                        if (receipt == null
                                || !lastReadMessageId.equals(receipt.messageId)) {
                            callback.onError(
                                    new IllegalStateException(
                                            "Read receipt response is incomplete."
                                    )
                            );
                            return;
                        }
                        callback.onSuccess(receipt);
                    }

                    @Override
                    public void onFailure(
                            Call<MarkReadResponseDto> call,
                            Throwable error
                    ) {
                        callback.onError(error);
                    }
                });
    }

    public void createGroupConversation(
            String title,
            List<String> memberIds,
            ConversationCallback callback
    ) {
        Objects.requireNonNull(callback, "callback");
        CreateGroupConversationRequestDto request =
                new CreateGroupConversationRequestDto(title, memberIds);
        apiService.createGroupConversation(request)
                .enqueue(new Callback<ConversationResponseDto>() {
                    @Override
                    public void onResponse(
                            Call<ConversationResponseDto> call,
                            Response<ConversationResponseDto> response
                    ) {
                        if (!response.isSuccessful()) {
                            callback.onError(new HttpException(response));
                            return;
                        }

                        ConversationResponseDto conversation = response.body();
                        if (conversation == null
                                || conversation.id == null
                                || conversation.id.trim().isEmpty()) {
                            callback.onError(
                                    new IllegalStateException(
                                            "Conversation response is incomplete."
                                    )
                            );
                            return;
                        }
                        callback.onSuccess(conversation);
                    }

                    @Override
                    public void onFailure(
                            Call<ConversationResponseDto> call,
                            Throwable error
                    ) {
                        callback.onError(error);
                    }
                });
    }

    public void sendMessage(
            String conversationId,
            String clientId,
            String text,
            MessageCallback callback
    ) {
        Objects.requireNonNull(callback, "callback");
        CreateMessageRequestDto request = new CreateMessageRequestDto(clientId, text);
        apiService.sendMessage(conversationId, request).enqueue(new Callback<MessageDto>() {
            @Override
            public void onResponse(
                    Call<MessageDto> call,
                    Response<MessageDto> response
            ) {
                if (!response.isSuccessful()) {
                    callback.onError(new HttpException(response));
                    return;
                }

                MessageDto message = response.body();
                if (message == null || message.id == null || message.senderId == null) {
                    callback.onError(
                            new IllegalStateException("Sent message response is incomplete.")
                    );
                    return;
                }
                callback.onSuccess(message);
            }

            @Override
            public void onFailure(Call<MessageDto> call, Throwable error) {
                callback.onError(error);
            }
        });
    }

    public void recallMessage(
            String conversationId,
            String messageId,
            MessageCallback callback
    ) {
        Objects.requireNonNull(callback, "callback");
        apiService.recallMessage(conversationId, messageId).enqueue(new Callback<MessageDto>() {
            @Override
            public void onResponse(
                    Call<MessageDto> call,
                    Response<MessageDto> response
            ) {
                if (!response.isSuccessful()) {
                    callback.onError(new HttpException(response));
                    return;
                }
                MessageDto message = response.body();
                if (message == null || message.id == null) {
                    callback.onError(
                            new IllegalStateException("Recalled message response is incomplete.")
                    );
                    return;
                }
                callback.onSuccess(message);
            }

            @Override
            public void onFailure(Call<MessageDto> call, Throwable error) {
                callback.onError(error);
            }
        });
    }

    public void sendMediaMessage(
            String conversationId,
            String clientId,
            String messageType,
            MediaUploadFile mediaFile,
            MessageCallback callback
    ) {
        sendMediaMessage(conversationId, clientId, messageType, mediaFile, null, callback);
    }

    public void sendMediaMessage(
            String conversationId,
            String clientId,
            String messageType,
            MediaUploadFile mediaFile,
            Long durationMs,
            MessageCallback callback
    ) {
        Objects.requireNonNull(callback, "callback");
        apiService.uploadMedia(mediaFile.part).enqueue(
                new Callback<MediaUploadResponseDto>() {
                    @Override
                    public void onResponse(
                            Call<MediaUploadResponseDto> call,
                            Response<MediaUploadResponseDto> response
                    ) {
                        if (!response.isSuccessful()) {
                            callback.onError(new HttpException(response));
                            return;
                        }

                        MediaUploadResponseDto uploadedMedia = response.body();
                        if (uploadedMedia == null
                                || uploadedMedia.url == null
                                || uploadedMedia.fileName == null
                                || uploadedMedia.mimeType == null) {
                            callback.onError(
                                    new IllegalStateException(
                                            "Media upload response is incomplete."
                                    )
                            );
                            return;
                        }
                        sendUploadedMediaMessage(
                                conversationId,
                                clientId,
                                messageType,
                                uploadedMedia,
                                durationMs,
                                callback
                        );
                    }

                    @Override
                    public void onFailure(
                            Call<MediaUploadResponseDto> call,
                            Throwable error
                    ) {
                        callback.onError(error);
                    }
                }
        );
    }

    public void sendLocationMessage(
            String conversationId,
            String clientId,
            double latitude,
            double longitude,
            MessageCallback callback
    ) {
        Objects.requireNonNull(callback, "callback");
        CreateMessageRequestDto request = CreateMessageRequestDto.forLocation(
                clientId,
                latitude,
                longitude
        );
        enqueueSendMessage(conversationId, request, callback);
    }

    private void sendUploadedMediaMessage(
            String conversationId,
            String clientId,
            String messageType,
            MediaUploadResponseDto uploadedMedia,
            Long durationMs,
            MessageCallback callback
    ) {
        CreateMessageRequestDto request = "AUDIO".equals(messageType)
                ? CreateMessageRequestDto.forAudio(
                        clientId,
                        uploadedMedia.url,
                        uploadedMedia.fileName,
                        uploadedMedia.mimeType,
                        durationMs
                )
                : new CreateMessageRequestDto(
                        clientId,
                        messageType,
                        null,
                        uploadedMedia.url,
                        uploadedMedia.fileName,
                        uploadedMedia.mimeType
                );
        enqueueSendMessage(conversationId, request, callback);
    }

    private void enqueueSendMessage(
            String conversationId,
            CreateMessageRequestDto request,
            MessageCallback callback
    ) {
        apiService.sendMessage(conversationId, request).enqueue(new Callback<MessageDto>() {
            @Override
            public void onResponse(
                    Call<MessageDto> call,
                    Response<MessageDto> response
            ) {
                if (!response.isSuccessful()) {
                    callback.onError(new HttpException(response));
                    return;
                }

                MessageDto message = response.body();
                if (message == null || message.id == null || message.senderId == null) {
                    callback.onError(
                            new IllegalStateException("Sent message response is incomplete.")
                    );
                    return;
                }
                callback.onSuccess(message);
            }

            @Override
            public void onFailure(Call<MessageDto> call, Throwable error) {
                callback.onError(error);
            }
        });
    }

    public interface ConversationsCallback {
        void onSuccess(List<ConversationListItemDto> conversations);

        void onError(Throwable error);
    }

    public interface UserCallback {
        void onSuccess(UserDto user);

        void onError(Throwable error);
    }

    public interface UserSearchCallback {
        void onSuccess(List<UserDto> users);

        void onError(Throwable error);
    }

    public interface ConversationCallback {
        void onSuccess(ConversationResponseDto conversation);

        void onError(Throwable error);
    }

    public interface MessagesCallback {
        void onSuccess(List<MessageDto> messages);

        void onError(Throwable error);
    }

    public interface ReadReceiptCallback {
        void onSuccess(MarkReadResponseDto receipt);

        void onError(Throwable error);
    }

    public interface MessageCallback {
        void onSuccess(MessageDto message);

        void onError(Throwable error);
    }

    public void uploadMedia(
            MediaUploadFile mediaFile,
            MediaUploadCallback callback
    ) {
        Objects.requireNonNull(callback, "callback");
        apiService.uploadMedia(mediaFile.part).enqueue(new Callback<MediaUploadResponseDto>() {
            @Override
            public void onResponse(
                    Call<MediaUploadResponseDto> call,
                    Response<MediaUploadResponseDto> response
            ) {
                if (!response.isSuccessful()) {
                    callback.onError(new HttpException(response));
                    return;
                }
                MediaUploadResponseDto body = response.body();
                if (body == null || body.url == null || body.url.trim().isEmpty()) {
                    callback.onError(
                            new IllegalStateException("Media upload response is incomplete.")
                    );
                    return;
                }
                callback.onSuccess(body);
            }

            @Override
            public void onFailure(Call<MediaUploadResponseDto> call, Throwable error) {
                callback.onError(error);
            }
        });
    }

    public void getConversationMembers(
            String conversationId,
            MembersCallback callback
    ) {
        Objects.requireNonNull(callback, "callback");
        apiService.getConversationMembers(conversationId)
                .enqueue(new Callback<List<ConversationMemberDto>>() {
                    @Override
                    public void onResponse(
                            Call<List<ConversationMemberDto>> call,
                            Response<List<ConversationMemberDto>> response
                    ) {
                        if (!response.isSuccessful()) {
                            callback.onError(new HttpException(response));
                            return;
                        }
                        List<ConversationMemberDto> members = response.body();
                        if (members == null) {
                            callback.onError(
                                    new IllegalStateException("Members response body is missing.")
                            );
                            return;
                        }
                        callback.onSuccess(members);
                    }

                    @Override
                    public void onFailure(
                            Call<List<ConversationMemberDto>> call,
                            Throwable error
                    ) {
                        callback.onError(error);
                    }
                });
    }

    public void addConversationMembers(
            String conversationId,
            List<String> memberIds,
            MembersCallback callback
    ) {
        Objects.requireNonNull(callback, "callback");
        AddGroupMembersRequestDto request = new AddGroupMembersRequestDto(memberIds);
        apiService.addConversationMembers(conversationId, request)
                .enqueue(new Callback<List<ConversationMemberDto>>() {
                    @Override
                    public void onResponse(
                            Call<List<ConversationMemberDto>> call,
                            Response<List<ConversationMemberDto>> response
                    ) {
                        if (!response.isSuccessful()) {
                            callback.onError(new HttpException(response));
                            return;
                        }
                        List<ConversationMemberDto> members = response.body();
                        if (members == null) {
                            callback.onError(
                                    new IllegalStateException("Members response body is missing.")
                            );
                            return;
                        }
                        callback.onSuccess(members);
                    }

                    @Override
                    public void onFailure(
                            Call<List<ConversationMemberDto>> call,
                            Throwable error
                    ) {
                        callback.onError(error);
                    }
                });
    }

    public void removeConversationMember(
            String conversationId,
            String memberUserId,
            ActionCallback callback
    ) {
        Objects.requireNonNull(callback, "callback");
        apiService.removeConversationMember(conversationId, memberUserId)
                .enqueue(new Callback<Void>() {
                    @Override
                    public void onResponse(Call<Void> call, Response<Void> response) {
                        if (!response.isSuccessful()) {
                            callback.onError(new HttpException(response));
                            return;
                        }
                        callback.onSuccess();
                    }

                    @Override
                    public void onFailure(Call<Void> call, Throwable error) {
                        callback.onError(error);
                    }
                });
    }

    public void deleteConversation(
            String conversationId,
            ActionCallback callback
    ) {
        Objects.requireNonNull(callback, "callback");
        apiService.deleteConversation(conversationId)
                .enqueue(new Callback<Void>() {
                    @Override
                    public void onResponse(Call<Void> call, Response<Void> response) {
                        if (!response.isSuccessful()) {
                            callback.onError(new HttpException(response));
                            return;
                        }
                        callback.onSuccess();
                    }

                    @Override
                    public void onFailure(Call<Void> call, Throwable error) {
                        callback.onError(error);
                    }
                });
    }

    public interface ActionCallback {
        void onSuccess();

        void onError(Throwable error);
    }

    public interface MembersCallback {
        void onSuccess(List<ConversationMemberDto> members);

        void onError(Throwable error);
    }

    public interface MediaUploadCallback {
        void onSuccess(MediaUploadResponseDto response);

        void onError(Throwable error);
    }
}
