package vn.edu.course.chat.ui.inbox;

import java.util.Locale;

import vn.edu.course.chat.data.remote.dto.ConversationListItemDto;
import vn.edu.course.chat.data.remote.dto.ConversationPeerDto;

final class ConversationTitle {
    private ConversationTitle() {
    }

    static String getTitle(
            ConversationListItemDto conversation,
            String directFallback,
            String groupFallback
    ) {
        if ("GROUP".equals(conversation.type)) {
            return hasText(conversation.title) ? conversation.title.trim() : groupFallback;
        }

        ConversationPeerDto peer = conversation.peerUser;
        return peer != null && hasText(peer.displayName)
                ? peer.displayName.trim()
                : directFallback;
    }

    static String getDisplayTitle(
            ConversationListItemDto conversation,
            String directFallback,
            String groupFallback,
            String groupTitleFormat
    ) {
        String title = getTitle(conversation, directFallback, groupFallback);
        if ("GROUP".equals(conversation.type) && hasText(conversation.title)) {
            return String.format(Locale.ROOT, groupTitleFormat, title);
        }
        return title;
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
