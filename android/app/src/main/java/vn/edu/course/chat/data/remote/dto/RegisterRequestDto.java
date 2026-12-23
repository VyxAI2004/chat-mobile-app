package vn.edu.course.chat.data.remote.dto;

import com.google.gson.annotations.SerializedName;

public class RegisterRequestDto {
    @SerializedName("phone")
    public final String phone;

    @SerializedName("password")
    public final String password;

    @SerializedName("display_name")
    public final String displayName;

    public RegisterRequestDto(String phone, String password, String displayName) {
        this.phone = phone;
        this.password = password;
        this.displayName = displayName;
    }
}
