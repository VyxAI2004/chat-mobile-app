package vn.edu.course.chat.data.remote.dto;

import com.google.gson.annotations.SerializedName;

public class UserDto {
    @SerializedName("id")
    public String id;

    @SerializedName("phone")
    public String phone;

    @SerializedName("display_name")
    public String displayName;

    @SerializedName("avatar_url")
    public String avatarUrl;

    @SerializedName("status_text")
    public String statusText;

    @SerializedName("created_at")
    public String createdAt;
}
