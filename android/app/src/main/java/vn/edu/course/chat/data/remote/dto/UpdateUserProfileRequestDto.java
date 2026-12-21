package vn.edu.course.chat.data.remote.dto;

import com.google.gson.annotations.SerializedName;

public class UpdateUserProfileRequestDto {
    @SerializedName("display_name")
    public final String displayName;

    @SerializedName("status_text")
    public final String statusText;

    public UpdateUserProfileRequestDto(String displayName, String statusText) {
        this.displayName = displayName;
        this.statusText = statusText;
    }
}
