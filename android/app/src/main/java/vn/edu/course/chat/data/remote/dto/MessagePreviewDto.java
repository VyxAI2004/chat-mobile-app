package vn.edu.course.chat.data.remote.dto;

import com.google.gson.annotations.SerializedName;

public class MessagePreviewDto {
    @SerializedName("type")
    public String type;

    @SerializedName("text")
    public String text;

    @SerializedName("server_time_ms")
    public long serverTimeMs;

    @SerializedName("recalled")
    public boolean recalled;
}
