package vn.edu.course.chat.data.remote.dto;

import com.google.gson.annotations.SerializedName;

import java.util.List;

public class AddGroupMembersRequestDto {
    @SerializedName("member_ids")
    public final List<String> memberIds;

    public AddGroupMembersRequestDto(List<String> memberIds) {
        this.memberIds = memberIds;
    }
}
