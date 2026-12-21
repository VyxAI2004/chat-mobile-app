package vn.edu.course.chat.data.remote.dto;

import com.google.gson.annotations.SerializedName;

public class AuthResponseDto {
    @SerializedName("access_token")
    public String accessToken;

    @SerializedName("token_type")
    public String tokenType;

    @SerializedName("user")
    public UserDto user;
}
