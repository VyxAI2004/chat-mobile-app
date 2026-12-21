package vn.edu.course.chat.data.remote.dto;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import com.google.gson.Gson;

import org.junit.Test;

public class ConversationListItemDtoTest {
    @Test
    public void parsesConversationListResponseFields() {
        String json = "[{"
                + "\"id\":\"conversation-id\","
                + "\"type\":\"GROUP\","
                + "\"title\":\"Project team\","
                + "\"created_by\":\"user-id\","
                + "\"created_at\":\"2026-12-22T00:00:00Z\","
                + "\"last_message\":{\"type\":\"TEXT\",\"text\":\"Hello\"},"
                + "\"unread_count\":3"
                + "},{"
                + "\"id\":\"empty-conversation\","
                + "\"type\":\"DIRECT\","
                + "\"title\":null,"
                + "\"created_by\":\"user-id\","
                + "\"created_at\":\"2026-12-22T00:00:00Z\","
                + "\"last_message\":null,"
                + "\"unread_count\":0"
                + "}]";

        ConversationListItemDto[] conversations =
                new Gson().fromJson(json, ConversationListItemDto[].class);

        assertEquals(2, conversations.length);
        assertEquals("conversation-id", conversations[0].id);
        assertEquals("GROUP", conversations[0].type);
        assertEquals("Project team", conversations[0].title);
        assertEquals("user-id", conversations[0].createdBy);
        assertEquals("2026-12-22T00:00:00Z", conversations[0].createdAt);
        assertNotNull(conversations[0].lastMessage);
        assertEquals("TEXT", conversations[0].lastMessage.type);
        assertEquals("Hello", conversations[0].lastMessage.text);
        assertEquals(3, conversations[0].unreadCount);

        assertEquals("DIRECT", conversations[1].type);
        assertNull(conversations[1].title);
        assertNull(conversations[1].lastMessage);
        assertEquals(0, conversations[1].unreadCount);
    }
}
