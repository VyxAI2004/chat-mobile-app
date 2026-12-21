package vn.edu.course.chat.data.remote.dto;

import com.google.gson.annotations.SerializedName;

public final class MarkReadResponseDto {
    @SerializedName("message_id")
    public String messageId;

    @SerializedName("user_id")
    public String userId;

    @SerializedName("delivered_at")
    public String deliveredAt;

    @SerializedName("read_at")
    public String readAt;
}
