package vn.edu.course.chat.ui.inbox;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import vn.edu.course.chat.data.remote.dto.ConversationListItemDto;

public final class InboxFilter {
    public static final int MODE_ALL = 0;
    public static final int MODE_UNREAD = 1;
    public static final int MODE_GROUP = 2;

    private InboxFilter() {
    }

    public static List<ConversationListItemDto> filter(
            List<ConversationListItemDto> conversations,
            int filterMode,
            String rawQuery,
            String directFallbackTitle,
            String groupFallbackTitle
    ) {
        List<ConversationListItemDto> filtered = new ArrayList<>();
        if (conversations == null || conversations.isEmpty()) {
            return filtered;
        }

        String query = rawQuery == null ? "" : rawQuery.trim().toLowerCase(Locale.ROOT);
        for (ConversationListItemDto conversation : conversations) {
            if (filterMode == MODE_UNREAD && conversation.unreadCount <= 0) {
                continue;
            }
            if (filterMode == MODE_GROUP && !"GROUP".equals(conversation.type)) {
                continue;
            }
            if (!query.isEmpty()) {
                String title = ConversationTitle.getTitle(
                        conversation,
                        directFallbackTitle,
                        groupFallbackTitle
                ).toLowerCase(Locale.ROOT);
                String preview = conversation.lastMessage != null
                        && conversation.lastMessage.text != null
                        ? conversation.lastMessage.text.toLowerCase(Locale.ROOT)
                        : "";
                if (!title.contains(query) && !preview.contains(query)) {
                    continue;
                }
            }
            filtered.add(conversation);
        }
        return filtered;
    }

    public static int countTotalUnread(List<ConversationListItemDto> conversations) {
        if (conversations == null || conversations.isEmpty()) {
            return 0;
        }
        int total = 0;
        for (ConversationListItemDto conversation : conversations) {
            total += Math.max(0, conversation.unreadCount);
        }
        return total;
    }
}
