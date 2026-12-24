package vn.edu.course.chat.data.remote.dto;

import com.google.gson.annotations.SerializedName;

public class MessageDto {
    @SerializedName("id")
    public String id;

    @SerializedName("client_id")
    public String clientId;

    @SerializedName("conversation_id")
    public String conversationId;

    @SerializedName("sender_id")
    public String senderId;

    @SerializedName("type")
    public String type;

    @SerializedName("text")
    public String text;

    @SerializedName("media_url")
    public String mediaUrl;

    @SerializedName("file_name")
    public String fileName;

    @SerializedName("mime_type")
    public String mimeType;

    @SerializedName("duration_ms")
    public Long durationMs;

    @SerializedName("latitude")
    public Double latitude;

    @SerializedName("longitude")
    public Double longitude;

    @SerializedName("server_time_ms")
    public long serverTimeMs;

    @SerializedName("created_at")
    public String createdAt;

    @SerializedName("read_by_peer")
    public boolean readByPeer;

    @SerializedName("recalled")
    public boolean recalled;
}
