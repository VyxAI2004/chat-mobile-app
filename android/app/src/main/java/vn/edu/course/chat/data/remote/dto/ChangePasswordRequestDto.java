package vn.edu.course.chat.data.remote.dto;

import com.google.gson.annotations.SerializedName;

public class ChangePasswordRequestDto {
    @SerializedName("current_password")
    public final String currentPassword;

    @SerializedName("new_password")
    public final String newPassword;

    public ChangePasswordRequestDto(String currentPassword, String newPassword) {
        this.currentPassword = currentPassword;
        this.newPassword = newPassword;
    }
}
