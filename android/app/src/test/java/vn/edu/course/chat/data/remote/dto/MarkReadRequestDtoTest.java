package vn.edu.course.chat.data.remote.dto;

import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;

import org.junit.Test;

public class MarkReadRequestDtoTest {
    @Test
    public void serializesLastReadMessageId() {
        String requestJson = new Gson().toJson(
                new MarkReadRequestDto("message-id")
        );

        assertTrue(requestJson.contains("\"last_read_message_id\":\"message-id\""));
    }
}
