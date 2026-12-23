package vn.edu.course.chat.data.remote.dto;

import com.google.gson.annotations.SerializedName;

public class UpdateUserProfileRequestDto {
    @SerializedName("display_name")
    public final String displayName;

    @SerializedName("status_text")
    public final String statusText;

    @SerializedName("avatar_url")
    public final String avatarUrl;

    public UpdateUserProfileRequestDto(String displayName, String statusText) {
        this(displayName, statusText, null);
    }

    public UpdateUserProfileRequestDto(
            String displayName,
            String statusText,
            String avatarUrl
    ) {
        this.displayName = displayName;
        this.statusText = statusText;
        this.avatarUrl = avatarUrl;
    }
}
