package vn.edu.course.chat.ui.inbox;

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

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
