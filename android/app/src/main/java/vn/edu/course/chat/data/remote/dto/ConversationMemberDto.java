package vn.edu.course.chat.data.remote.dto;

import com.google.gson.annotations.SerializedName;

public class ConversationMemberDto {
    @SerializedName("user_id")
    public String userId;

    @SerializedName("phone")
    public String phone;

    @SerializedName("display_name")
    public String displayName;

    @SerializedName("avatar_url")
    public String avatarUrl;

    @SerializedName("role")
    public String role;

    @SerializedName("joined_at")
    public String joinedAt;

    public boolean isOwner() {
        return "OWNER".equals(role);
    }
}
