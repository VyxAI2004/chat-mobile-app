package vn.edu.course.chat.data.remote.dto;

import com.google.gson.annotations.SerializedName;

public final class MarkReadRequestDto {
    @SerializedName("last_read_message_id")
    public final String lastReadMessageId;

    public MarkReadRequestDto(String lastReadMessageId) {
        this.lastReadMessageId = lastReadMessageId;
    }
}
