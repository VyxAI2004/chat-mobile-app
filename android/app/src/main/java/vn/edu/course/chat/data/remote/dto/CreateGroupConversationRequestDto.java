package vn.edu.course.chat.data.remote.dto;

import com.google.gson.annotations.SerializedName;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class CreateGroupConversationRequestDto {
    @SerializedName("type")
    public final String type = "GROUP";

    @SerializedName("title")
    public final String title;

    @SerializedName("member_ids")
    public final List<String> memberIds;

    public CreateGroupConversationRequestDto(String title, List<String> memberIds) {
        this.title = Objects.requireNonNull(title, "title");
        this.memberIds = new ArrayList<>(
                Objects.requireNonNull(memberIds, "memberIds")
        );
    }
}
