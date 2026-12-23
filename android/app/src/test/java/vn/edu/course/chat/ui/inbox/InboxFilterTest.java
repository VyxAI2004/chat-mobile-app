package vn.edu.course.chat.ui.inbox;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import vn.edu.course.chat.data.remote.dto.ConversationListItemDto;
import vn.edu.course.chat.data.remote.dto.ConversationPeerDto;
import vn.edu.course.chat.data.remote.dto.MessagePreviewDto;

public class InboxFilterTest {
    @Test
    public void filtersByUnreadAndGroupAndQuery() {
        ConversationListItemDto directUnread = makeDirect("1", "Minh Anh", "Hello there", 2);
        ConversationListItemDto groupRead = makeGroup("2", "Android Team", "Meeting at 8", 0);
        ConversationListItemDto directRead = makeDirect("3", "Hoang Nam", "See you", 0);
        List<ConversationListItemDto> all = Arrays.asList(directUnread, groupRead, directRead);

        assertEquals(3, InboxFilter.filter(all, InboxFilter.MODE_ALL, "", "Direct", "Group").size());
        assertEquals(1, InboxFilter.filter(all, InboxFilter.MODE_UNREAD, "", "Direct", "Group").size());
        assertEquals(1, InboxFilter.filter(all, InboxFilter.MODE_GROUP, "", "Direct", "Group").size());
        assertEquals(1, InboxFilter.filter(all, InboxFilter.MODE_ALL, "meeting", "Direct", "Group").size());
        assertEquals(1, InboxFilter.filter(all, InboxFilter.MODE_ALL, "minh", "Direct", "Group").size());
        assertEquals(2, InboxFilter.countTotalUnread(all));
    }

    private ConversationListItemDto makeDirect(String id, String name, String text, int unread) {
        ConversationListItemDto item = new ConversationListItemDto();
        item.id = id;
        item.type = "DIRECT";
        item.unreadCount = unread;
        item.peerUser = new ConversationPeerDto();
        item.peerUser.id = "u-" + id;
        item.peerUser.displayName = name;
        item.lastMessage = new MessagePreviewDto();
        item.lastMessage.text = text;
        return item;
    }

    private ConversationListItemDto makeGroup(String id, String title, String text, int unread) {
        ConversationListItemDto item = new ConversationListItemDto();
        item.id = id;
        item.type = "GROUP";
        item.title = title;
        item.unreadCount = unread;
        item.lastMessage = new MessagePreviewDto();
        item.lastMessage.text = text;
        return item;
    }
}
