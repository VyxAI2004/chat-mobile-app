package vn.edu.course.chat.data.remote.dto;

import com.google.gson.annotations.SerializedName;

public class CreateDirectConversationRequestDto {
    @SerializedName("type")
    public final String type = "DIRECT";

    @SerializedName("peer_user_id")
    public final String peerUserId;

    public CreateDirectConversationRequestDto(String peerUserId) {
        this.peerUserId = peerUserId;
    }
}
