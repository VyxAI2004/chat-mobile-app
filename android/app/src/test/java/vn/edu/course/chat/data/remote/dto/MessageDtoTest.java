package vn.edu.course.chat.data.remote.dto;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;

import org.junit.Test;

public class MessageDtoTest {
    @Test
    public void parsesMessageAndCreateRequestContract() {
        String json = "{"
                + "\"id\":\"message-id\","
                + "\"client_id\":\"client-id\","
                + "\"conversation_id\":\"conversation-id\","
                + "\"sender_id\":\"sender-id\","
                + "\"type\":\"TEXT\","
                + "\"text\":\"Hello\","
                + "\"server_time_ms\":1700000000000,"
                + "\"created_at\":\"2026-12-22T00:00:00Z\""
                + "}";

        MessageDto message = new Gson().fromJson(json, MessageDto.class);
        CreateMessageRequestDto request = new CreateMessageRequestDto("client-id", "Hello");
        String requestJson = new Gson().toJson(request);

        assertEquals("message-id", message.id);
        assertEquals("conversation-id", message.conversationId);
        assertEquals("sender-id", message.senderId);
        assertEquals("TEXT", message.type);
        assertEquals("Hello", message.text);
        assertEquals(1_700_000_000_000L, message.serverTimeMs);
        assertTrue(requestJson.contains("\"client_id\":\"client-id\""));
        assertTrue(requestJson.contains("\"type\":\"TEXT\""));
        assertTrue(requestJson.contains("\"text\":\"Hello\""));
    }
}
