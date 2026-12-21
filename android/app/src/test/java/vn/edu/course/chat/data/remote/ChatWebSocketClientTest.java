package vn.edu.course.chat.data.remote;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import okhttp3.Request;
import vn.edu.course.chat.data.remote.dto.MessageDto;

public class ChatWebSocketClientTest {
    @Test
    public void convertsHttpBaseUrlToWebSocketEndpoint() {
        String socketUrl = ChatWebSocketClient.buildWebSocketUrl("http://10.0.2.2:8080/");
        Request request = new Request.Builder().url(socketUrl).build();

        assertEquals("ws://10.0.2.2:8080/ws", socketUrl);
        assertEquals("http", request.url().scheme());
        assertEquals("/ws", request.url().encodedPath());
        assertNull(request.url().queryParameter("token"));
    }

    @Test
    public void convertsHttpsBaseUrlToSecureWebSocketEndpoint() {
        String socketUrl = ChatWebSocketClient.buildWebSocketUrl("https://chat.example.com/");

        assertEquals("wss://chat.example.com/ws", socketUrl);
    }

    @Test
    public void parsesOnlyNewMessageEvents() {
        String messageEvent = "{"
                + "\"type\":\"message.created\","
                + "\"message\":{"
                + "\"id\":\"message-id\","
                + "\"conversation_id\":\"conversation-id\","
                + "\"sender_id\":\"sender-id\","
                + "\"type\":\"TEXT\","
                + "\"text\":\"Hello\","
                + "\"server_time_ms\":1700000000000"
                + "}}";
        String receiptEvent = "{\"type\":\"receipt.updated\"}";

        MessageDto message = ChatWebSocketClient.parseMessageEvent(messageEvent);

        assertEquals("message-id", message.id);
        assertEquals("conversation-id", message.conversationId);
        assertEquals("Hello", message.text);
        assertNull(ChatWebSocketClient.parseMessageEvent(receiptEvent));
    }
}
