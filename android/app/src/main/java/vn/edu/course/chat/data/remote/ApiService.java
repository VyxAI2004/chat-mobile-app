package vn.edu.course.chat.data.remote;

import java.util.List;

import okhttp3.MultipartBody;
import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.DELETE;
import retrofit2.http.GET;
import retrofit2.http.Multipart;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.Part;
import retrofit2.http.Path;
import retrofit2.http.Query;
import retrofit2.http.Streaming;
import vn.edu.course.chat.data.remote.dto.AddGroupMembersRequestDto;
import vn.edu.course.chat.data.remote.dto.AuthResponseDto;
import vn.edu.course.chat.data.remote.dto.ChangePasswordRequestDto;
import vn.edu.course.chat.data.remote.dto.ConversationListItemDto;
import vn.edu.course.chat.data.remote.dto.ConversationMemberDto;
import vn.edu.course.chat.data.remote.dto.ConversationResponseDto;
import vn.edu.course.chat.data.remote.dto.CreateDirectConversationRequestDto;
import vn.edu.course.chat.data.remote.dto.CreateGroupConversationRequestDto;
import vn.edu.course.chat.data.remote.dto.CreateMessageRequestDto;
import vn.edu.course.chat.data.remote.dto.LoginRequestDto;
import vn.edu.course.chat.data.remote.dto.MarkReadRequestDto;
import vn.edu.course.chat.data.remote.dto.MarkReadResponseDto;
import vn.edu.course.chat.data.remote.dto.MediaUploadResponseDto;
import vn.edu.course.chat.data.remote.dto.MessageDto;
import vn.edu.course.chat.data.remote.dto.RegisterRequestDto;
import vn.edu.course.chat.data.remote.dto.UpdateUserProfileRequestDto;
import vn.edu.course.chat.data.remote.dto.UserDto;

public interface ApiService {
    @POST("api/auth/login")
    Call<AuthResponseDto> login(@Body LoginRequestDto request);

    @POST("api/auth/register")
    Call<AuthResponseDto> register(@Body RegisterRequestDto request);

    @GET("api/conversations")
    Call<List<ConversationListItemDto>> getConversations();

    @GET("api/users/search")
    Call<List<UserDto>> searchUsers(
            @Query("phone") String phone,
            @Query("limit") int limit
    );

    @POST("api/conversations")
    Call<ConversationResponseDto> createDirectConversation(
            @Body CreateDirectConversationRequestDto request
    );

    @POST("api/conversations")
    Call<ConversationResponseDto> createGroupConversation(
            @Body CreateGroupConversationRequestDto request
    );

    @GET("api/conversations/{conversationId}/messages")
    Call<List<MessageDto>> getMessages(
            @Path("conversationId") String conversationId,
            @Query("limit") int limit
    );

    @POST("api/conversations/{conversationId}/read")
    Call<MarkReadResponseDto> markConversationRead(
            @Path("conversationId") String conversationId,
            @Body MarkReadRequestDto request
    );

    @GET("api/conversations/{conversationId}/members")
    Call<List<ConversationMemberDto>> getConversationMembers(
            @Path("conversationId") String conversationId
    );

    @POST("api/conversations/{conversationId}/members")
    Call<List<ConversationMemberDto>> addConversationMembers(
            @Path("conversationId") String conversationId,
            @Body AddGroupMembersRequestDto request
    );

    @DELETE("api/conversations/{conversationId}/members/{memberUserId}")
    Call<Void> removeConversationMember(
            @Path("conversationId") String conversationId,
            @Path("memberUserId") String memberUserId
    );

    @DELETE("api/conversations/{conversationId}")
    Call<Void> deleteConversation(
            @Path("conversationId") String conversationId
    );

    @POST("api/conversations/{conversationId}/messages")
    Call<MessageDto> sendMessage(
            @Path("conversationId") String conversationId,
            @Body CreateMessageRequestDto request
    );

    @POST("api/conversations/{conversationId}/messages/{messageId}/recall")
    Call<MessageDto> recallMessage(
            @Path("conversationId") String conversationId,
            @Path("messageId") String messageId
    );

    @Multipart
    @POST("api/media/upload")
    Call<MediaUploadResponseDto> uploadMedia(@Part MultipartBody.Part file);

    @Streaming
    @GET("api/{mediaPath}")
    Call<ResponseBody> getMedia(
            @Path(value = "mediaPath", encoded = true) String mediaPath
    );

    @GET("api/users/me")
    Call<UserDto> getCurrentUser();

    @PATCH("api/users/me")
    Call<UserDto> updateCurrentUser(@Body UpdateUserProfileRequestDto request);

    @POST("api/users/me/password")
    Call<Void> changePassword(@Body ChangePasswordRequestDto request);
}
