package vn.edu.course.chat.data.remote.dto;

import static org.junit.Assert.assertEquals;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.Test;

public class UpdateUserProfileRequestDtoTest {
    @Test
    public void serializesEditableProfileFieldsAndAllowsClearingStatus() {
        String json = new Gson().toJson(
                new UpdateUserProfileRequestDto("Alex", "")
        );
        JsonObject request = JsonParser.parseString(json).getAsJsonObject();

        assertEquals("Alex", request.get("display_name").getAsString());
        assertEquals("", request.get("status_text").getAsString());
        assertEquals(2, request.size());
    }
}
