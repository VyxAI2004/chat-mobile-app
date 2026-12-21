package vn.edu.course.chat.data.remote;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.Path;
import retrofit2.http.Query;
import vn.edu.course.chat.data.remote.dto.AuthResponseDto;
import vn.edu.course.chat.data.remote.dto.ConversationListItemDto;
import vn.edu.course.chat.data.remote.dto.ConversationResponseDto;
import vn.edu.course.chat.data.remote.dto.CreateDirectConversationRequestDto;
import vn.edu.course.chat.data.remote.dto.CreateGroupConversationRequestDto;
import vn.edu.course.chat.data.remote.dto.CreateMessageRequestDto;
import vn.edu.course.chat.data.remote.dto.LoginRequestDto;
import vn.edu.course.chat.data.remote.dto.MessageDto;
import vn.edu.course.chat.data.remote.dto.UpdateUserProfileRequestDto;
import vn.edu.course.chat.data.remote.dto.UserDto;

public interface ApiService {
    @POST("api/auth/login")
    Call<AuthResponseDto> login(@Body LoginRequestDto request);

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

    @POST("api/conversations/{conversationId}/messages")
    Call<MessageDto> sendMessage(
            @Path("conversationId") String conversationId,
            @Body CreateMessageRequestDto request
    );

    @GET("api/users/me")
    Call<UserDto> getCurrentUser();

    @PATCH("api/users/me")
    Call<UserDto> updateCurrentUser(@Body UpdateUserProfileRequestDto request);
}
