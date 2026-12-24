package vn.edu.course.chat.ui.chat;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import vn.edu.course.chat.data.remote.dto.MessageDto;

public final class MessageSearchFilter {
    private MessageSearchFilter() {
    }

    public static List<MessageDto> filter(List<MessageDto> messages, String rawQuery) {
        List<MessageDto> matches = new ArrayList<>();
        if (messages == null || messages.isEmpty() || rawQuery == null) {
            return matches;
        }
        String query = rawQuery.trim().toLowerCase(Locale.ROOT);
        if (query.isEmpty()) {
            return matches;
        }
        for (int index = messages.size() - 1; index >= 0; index--) {
            MessageDto message = messages.get(index);
            if (matchesQuery(message, query)) {
                matches.add(message);
            }
        }
        return matches;
    }

    public static int countSharedMedia(List<MessageDto> messages) {
        if (messages == null || messages.isEmpty()) {
            return 0;
        }
        int count = 0;
        for (MessageDto message : messages) {
            if ("IMAGE".equals(message.type)
                    || "FILE".equals(message.type)
                    || "AUDIO".equals(message.type)) {
                count++;
            }
        }
        return count;
    }

    private static boolean matchesQuery(MessageDto message, String lowerQuery) {
        if (message == null || message.recalled) {
            return false;
        }
        if (message.text != null
                && message.text.toLowerCase(Locale.ROOT).contains(lowerQuery)) {
            return true;
        }
        return message.fileName != null
                && message.fileName.toLowerCase(Locale.ROOT).contains(lowerQuery);
    }
}
