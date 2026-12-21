package vn.edu.course.chat.data.remote.dto;

import com.google.gson.annotations.SerializedName;

public class MediaUploadResponseDto {
    @SerializedName("url")
    public String url;

    @SerializedName("file_name")
    public String fileName;

    @SerializedName("mime_type")
    public String mimeType;

    @SerializedName("size_bytes")
    public long sizeBytes;
}
