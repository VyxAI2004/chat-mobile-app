package vn.edu.course.chat.data.remote;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.POST;
import vn.edu.course.chat.data.remote.dto.AuthResponseDto;
import vn.edu.course.chat.data.remote.dto.ConversationListItemDto;
import vn.edu.course.chat.data.remote.dto.LoginRequestDto;

public interface ApiService {
    @POST("api/auth/login")
    Call<AuthResponseDto> login(@Body LoginRequestDto request);

    @GET("api/conversations")
    Call<List<ConversationListItemDto>> getConversations();
}
