package vn.edu.course.chat.data.remote.dto;

import static org.junit.Assert.assertEquals;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.Test;

import java.util.Arrays;

public class CreateGroupConversationRequestDtoTest {
    @Test
    public void serializesGroupConversationRequestForBackendContract() {
        String firstUserId = "3fa85f64-5717-4562-b3fc-2c963f66afa6";
        String secondUserId = "7fa85f64-5717-4562-b3fc-2c963f66afa7";

        String json = new Gson().toJson(new CreateGroupConversationRequestDto(
                "Project team",
                Arrays.asList(firstUserId, secondUserId)
        ));
        JsonObject request = JsonParser.parseString(json).getAsJsonObject();
        JsonArray memberIds = request.getAsJsonArray("member_ids");

        assertEquals("GROUP", request.get("type").getAsString());
        assertEquals("Project team", request.get("title").getAsString());
        assertEquals(firstUserId, memberIds.get(0).getAsString());
        assertEquals(secondUserId, memberIds.get(1).getAsString());
        assertEquals(3, request.size());
    }
}
