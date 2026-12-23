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

    @SerializedName("duration_ms")
    public final Long durationMs;

    @SerializedName("latitude")
    public final Double latitude;

    @SerializedName("longitude")
    public final Double longitude;

    public CreateMessageRequestDto(String clientId, String text) {
        this(clientId, "TEXT", text, null, null, null, null, null, null);
    }

    public CreateMessageRequestDto(
            String clientId,
            String type,
            String text,
            String mediaUrl,
            String fileName,
            String mimeType
    ) {
        this(clientId, type, text, mediaUrl, fileName, mimeType, null, null, null);
    }

    public CreateMessageRequestDto(
            String clientId,
            String type,
            String text,
            String mediaUrl,
            String fileName,
            String mimeType,
            Long durationMs,
            Double latitude,
            Double longitude
    ) {
        this.clientId = clientId;
        this.type = type;
        this.text = text;
        this.mediaUrl = mediaUrl;
        this.fileName = fileName;
        this.mimeType = mimeType;
        this.durationMs = durationMs;
        this.latitude = latitude;
        this.longitude = longitude;
    }

    public static CreateMessageRequestDto forAudio(
            String clientId,
            String mediaUrl,
            String fileName,
            String mimeType,
            Long durationMs
    ) {
        return new CreateMessageRequestDto(
                clientId,
                "AUDIO",
                null,
                mediaUrl,
                fileName,
                mimeType,
                durationMs,
                null,
                null
        );
    }

    public static CreateMessageRequestDto forLocation(
            String clientId,
            double latitude,
            double longitude
    ) {
        return new CreateMessageRequestDto(
                clientId,
                "LOCATION",
                null,
                null,
                null,
                null,
                null,
                latitude,
                longitude
        );
    }
}
