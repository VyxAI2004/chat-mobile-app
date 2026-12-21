package vn.edu.course.chat.data.remote.dto;

import static org.junit.Assert.assertEquals;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.Test;

public class CreateDirectConversationRequestDtoTest {
    @Test
    public void serializesDirectConversationRequestForBackendContract() {
        String peerUserId = "3fa85f64-5717-4562-b3fc-2c963f66afa6";

        String json = new Gson().toJson(
                new CreateDirectConversationRequestDto(peerUserId)
        );
        JsonObject request = JsonParser.parseString(json).getAsJsonObject();

        assertEquals("DIRECT", request.get("type").getAsString());
        assertEquals(peerUserId, request.get("peer_user_id").getAsString());
        assertEquals(2, request.size());
    }
}
