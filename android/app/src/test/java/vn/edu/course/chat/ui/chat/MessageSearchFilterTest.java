package vn.edu.course.chat.ui.chat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import vn.edu.course.chat.data.remote.dto.MessageDto;

public class MessageSearchFilterTest {
    @Test
    public void filtersMessagesByTextAndFileNameNewestFirst() {
        MessageDto first = makeMessage("m1", "TEXT", "Hello Android team", null);
        MessageDto file = makeMessage("m2", "FILE", null, "android_report.pdf");
        MessageDto other = makeMessage("m3", "IMAGE", null, "photo.jpg");
        List<MessageDto> all = Arrays.asList(first, file, other);

        List<MessageDto> results = MessageSearchFilter.filter(all, "  android ");

        assertEquals(2, results.size());
        assertEquals("m2", results.get(0).id);
        assertEquals("m1", results.get(1).id);
        assertTrue(MessageSearchFilter.filter(all, "   ").isEmpty());
        assertEquals(2, MessageSearchFilter.countSharedMedia(all));
    }

    private MessageDto makeMessage(String id, String type, String text, String fileName) {
        MessageDto message = new MessageDto();
        message.id = id;
        message.type = type;
        message.text = text;
        message.fileName = fileName;
        return message;
    }
}
