package vn.edu.course.chat.data.remote.dto;

import com.google.gson.annotations.SerializedName;

public class LoginRequestDto {
    @SerializedName("phone")
    public final String phone;

    @SerializedName("password")
    public final String password;

    public LoginRequestDto(String phone, String password) {
        this.phone = phone;
        this.password = password;
    }
}
