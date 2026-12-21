package vn.edu.course.chat.data.remote.dto;

import com.google.gson.annotations.SerializedName;

public final class ReceiptUpdatedEventDto {
    @SerializedName("conversation_id")
    public String conversationId;

    @SerializedName("user_id")
    public String userId;

    @SerializedName("message_id")
    public String messageId;

    @SerializedName("read_at")
    public Long readAt;
}
