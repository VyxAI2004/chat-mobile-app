package vn.edu.course.chat.data.remote.dto;

import com.google.gson.annotations.SerializedName;

public class CreateMessageRequestDto {
    @SerializedName("client_id")
    public final String clientId;

    @SerializedName("type")
    public final String type;

    @SerializedName("text")
    public final String text;

    @SerializedName("media_url")
    public final String mediaUrl;

    @SerializedName("file_name")
    public final String fileName;

    @SerializedName("mime_type")
    public final String mimeType;

    public CreateMessageRequestDto(String clientId, String text) {
        this(clientId, "TEXT", text, null, null, null);
    }

    public CreateMessageRequestDto(
            String clientId,
            String type,
            String text,
            String mediaUrl,
            String fileName,
            String mimeType
    ) {
        this.clientId = clientId;
        this.type = type;
        this.text = text;
        this.mediaUrl = mediaUrl;
        this.fileName = fileName;
        this.mimeType = mimeType;
    }
}
