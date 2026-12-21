package vn.edu.course.chat.data.remote.dto;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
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
                + "\"read_by_peer\":true,"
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
        assertTrue(message.readByPeer);
        assertEquals(1_700_000_000_000L, message.serverTimeMs);
        assertTrue(requestJson.contains("\"client_id\":\"client-id\""));
        assertTrue(requestJson.contains("\"type\":\"TEXT\""));
        assertTrue(requestJson.contains("\"text\":\"Hello\""));
    }

    @Test
    public void serializesImageMessageWithMediaMetadata() {
        CreateMessageRequestDto request = new CreateMessageRequestDto(
                "client-id",
                "IMAGE",
                null,
                "media/12345678-1234-1234-1234-123456789abc.jpg",
                "photo.jpg",
                "image/jpeg"
        );

        String requestJson = new Gson().toJson(request);

        assertTrue(requestJson.contains("\"type\":\"IMAGE\""));
        assertTrue(requestJson.contains(
                "\"media_url\":\"media/12345678-1234-1234-1234-123456789abc.jpg\""
        ));
        assertTrue(requestJson.contains("\"file_name\":\"photo.jpg\""));
        assertTrue(requestJson.contains("\"mime_type\":\"image/jpeg\""));
        assertFalse(requestJson.contains("\"text\""));
    }

    @Test
    public void serializesFileMessageWithMediaMetadata() {
        CreateMessageRequestDto request = new CreateMessageRequestDto(
                "client-id",
                "FILE",
                null,
                "media/12345678-1234-1234-1234-123456789abc.pdf",
                "document.pdf",
                "application/pdf"
        );

        String requestJson = new Gson().toJson(request);

        assertTrue(requestJson.contains("\"type\":\"FILE\""));
        assertTrue(requestJson.contains("\"file_name\":\"document.pdf\""));
        assertTrue(requestJson.contains("\"mime_type\":\"application/pdf\""));
    }
}
