package vn.edu.course.chat.data.remote.dto;

import com.google.gson.annotations.SerializedName;

public class ConversationListItemDto {
    @SerializedName("id")
    public String id;

    @SerializedName("type")
    public String type;

    @SerializedName("title")
    public String title;

    @SerializedName("created_by")
    public String createdBy;

    @SerializedName("created_at")
    public String createdAt;

    @SerializedName("last_message")
    public MessagePreviewDto lastMessage;

    @SerializedName("unread_count")
    public int unreadCount;

    @SerializedName("peer_user")
    public ConversationPeerDto peerUser;
}
