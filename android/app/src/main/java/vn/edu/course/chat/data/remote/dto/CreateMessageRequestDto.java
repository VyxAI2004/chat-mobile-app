package vn.edu.course.chat.data.remote.dto;

import com.google.gson.annotations.SerializedName;

public class CreateMessageRequestDto {
    @SerializedName("client_id")
    public final String clientId;

    @SerializedName("type")
    public final String type = "TEXT";

    @SerializedName("text")
    public final String text;

    public CreateMessageRequestDto(String clientId, String text) {
        this.clientId = clientId;
        this.text = text;
    }
}
