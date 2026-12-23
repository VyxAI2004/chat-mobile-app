package vn.edu.course.chat.ui.inbox;

import java.util.Locale;

import vn.edu.course.chat.data.remote.dto.ConversationListItemDto;
import vn.edu.course.chat.data.remote.dto.ConversationPeerDto;

public final class ConversationTitle {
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

    public static String getInitials(String name) {
        if (!hasText(name)) {
            return "?";
        }

        String[] words = name.trim().split("\\s+");
        String initials = firstLetterOrDigit(words[0]);
        if (words.length > 1) {
            initials += firstLetterOrDigit(words[words.length - 1]);
        }
        return initials.toUpperCase(Locale.ROOT);
    }

    private static String firstLetterOrDigit(String word) {
        for (int offset = 0; offset < word.length();) {
            int codePoint = word.codePointAt(offset);
            if (Character.isLetterOrDigit(codePoint)) {
                return new String(Character.toChars(codePoint));
            }
            offset += Character.charCount(codePoint);
        }
        return new String(Character.toChars(word.codePointAt(0)));
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
