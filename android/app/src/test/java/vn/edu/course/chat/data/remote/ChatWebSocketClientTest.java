package vn.edu.course.chat.data.remote;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import okhttp3.Request;
import vn.edu.course.chat.data.remote.dto.MessageDto;
import vn.edu.course.chat.data.remote.dto.ReceiptUpdatedEventDto;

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
    public void parsesMessageAndReceiptEvents() {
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
        String completeReceiptEvent = "{"
                + "\"type\":\"receipt.updated\","
                + "\"conversation_id\":\"conversation-id\","
                + "\"user_id\":\"reader-id\","
                + "\"message_id\":\"message-id\","
                + "\"read_at\":1700000000000"
                + "}";

        MessageDto message = ChatWebSocketClient.parseMessageEvent(messageEvent);

        assertEquals("message-id", message.id);
        assertEquals("conversation-id", message.conversationId);
        assertEquals("Hello", message.text);
        assertNull(ChatWebSocketClient.parseMessageEvent(receiptEvent));

        ReceiptUpdatedEventDto receipt =
                ChatWebSocketClient.parseReceiptEvent(completeReceiptEvent);
        assertEquals("conversation-id", receipt.conversationId);
        assertEquals("reader-id", receipt.userId);
        assertEquals("message-id", receipt.messageId);
        assertEquals(Long.valueOf(1_700_000_000_000L), receipt.readAt);
        assertNull(ChatWebSocketClient.parseReceiptEvent(messageEvent));

        String recalledEvent = "{\"type\":\"message.recalled\",\"message\":{"
                + "\"id\":\"message-id\","
                + "\"conversation_id\":\"conversation-id\","
                + "\"sender_id\":\"sender-id\","
                + "\"type\":\"TEXT\","
                + "\"recalled\":true,"
                + "\"server_time_ms\":1700000000000"
                + "}}";
        MessageDto recalled = ChatWebSocketClient.parseMessageRecalledEvent(recalledEvent);
        assertEquals("message-id", recalled.id);
        assertEquals(true, recalled.recalled);
        assertNull(ChatWebSocketClient.parseMessageEvent(recalledEvent));
    }
}
