package vn.edu.course.chat.data.remote.dto;

import static org.junit.Assert.assertEquals;

import com.google.gson.Gson;
import com.google.gson.JsonObject;

import org.junit.Test;

public class CallSignalDtoTest {
    private final Gson gson = new Gson();

    @Test
    public void serializesInviteAcceptRejectEndAndAudioSignals() {
        JsonObject invite = gson.toJsonTree(
                CallSignalDto.invite("call-1", "conv-1", "user-2")
        ).getAsJsonObject();
        assertEquals("call.invite", invite.get("type").getAsString());
        assertEquals("call-1", invite.get("call_id").getAsString());
        assertEquals("conv-1", invite.get("conversation_id").getAsString());
        assertEquals("user-2", invite.get("target_user_id").getAsString());

        JsonObject accept = gson.toJsonTree(CallSignalDto.accept("call-1")).getAsJsonObject();
        assertEquals("call.accept", accept.get("type").getAsString());

        JsonObject reject = gson.toJsonTree(
                CallSignalDto.reject("call-1", "busy")
        ).getAsJsonObject();
        assertEquals("call.reject", reject.get("type").getAsString());
        assertEquals("busy", reject.get("reason").getAsString());

        JsonObject end = gson.toJsonTree(CallSignalDto.end("call-1")).getAsJsonObject();
        assertEquals("call.end", end.get("type").getAsString());

        JsonObject audio = gson.toJsonTree(
                CallSignalDto.audio("call-1", "AAECAw==")
        ).getAsJsonObject();
        assertEquals("call.audio", audio.get("type").getAsString());
        assertEquals("AAECAw==", audio.get("data").getAsString());
    }
}
