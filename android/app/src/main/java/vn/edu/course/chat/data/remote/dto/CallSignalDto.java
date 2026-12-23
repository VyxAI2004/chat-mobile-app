package vn.edu.course.chat.data.remote.dto;

import com.google.gson.annotations.SerializedName;

public class CallSignalDto {
    @SerializedName("type")
    public String type;

    @SerializedName("call_id")
    public String callId;

    @SerializedName("conversation_id")
    public String conversationId;

    @SerializedName("target_user_id")
    public String targetUserId;

    @SerializedName("caller_id")
    public String callerId;

    @SerializedName("caller_name")
    public String callerName;

    @SerializedName("caller_avatar_url")
    public String callerAvatarUrl;

    @SerializedName("reason")
    public String reason;

    @SerializedName("data")
    public String data;

    public static CallSignalDto invite(
            String callId,
            String conversationId,
            String targetUserId
    ) {
        CallSignalDto dto = new CallSignalDto();
        dto.type = "call.invite";
        dto.callId = callId;
        dto.conversationId = conversationId;
        dto.targetUserId = targetUserId;
        return dto;
    }

    public static CallSignalDto accept(String callId) {
        CallSignalDto dto = new CallSignalDto();
        dto.type = "call.accept";
        dto.callId = callId;
        return dto;
    }

    public static CallSignalDto reject(String callId, String reason) {
        CallSignalDto dto = new CallSignalDto();
        dto.type = "call.reject";
        dto.callId = callId;
        dto.reason = reason;
        return dto;
    }

    public static CallSignalDto end(String callId) {
        CallSignalDto dto = new CallSignalDto();
        dto.type = "call.end";
        dto.callId = callId;
        return dto;
    }

    public static CallSignalDto audio(String callId, String base64Pcm) {
        CallSignalDto dto = new CallSignalDto();
        dto.type = "call.audio";
        dto.callId = callId;
        dto.data = base64Pcm;
        return dto;
    }
}
