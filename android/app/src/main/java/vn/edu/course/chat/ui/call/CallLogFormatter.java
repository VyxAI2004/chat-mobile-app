package vn.edu.course.chat.ui.call;

import android.content.Context;

import java.util.Locale;

import vn.edu.course.chat.R;

public final class CallLogFormatter {
    public static final String MISSED_TOKEN = "[CALL:MISSED]";
    private static final String COMPLETED_PREFIX = "[CALL:COMPLETED:";
    private static final String SUFFIX = "]";

    private CallLogFormatter() {
    }

    public static String encodeMissed() {
        return MISSED_TOKEN;
    }

    public static String encodeCompleted(long durationSeconds) {
        return COMPLETED_PREFIX + Math.max(0L, durationSeconds) + SUFFIX;
    }

    public static boolean isCallLog(String text) {
        return isMissedCall(text) || parseCompletedDurationSeconds(text) >= 0L;
    }

    public static boolean isMissedCall(String text) {
        return text != null && MISSED_TOKEN.equals(text.trim());
    }

    public static long parseCompletedDurationSeconds(String text) {
        if (text == null) {
            return -1L;
        }
        String trimmed = text.trim();
        if (!trimmed.startsWith(COMPLETED_PREFIX) || !trimmed.endsWith(SUFFIX)) {
            return -1L;
        }
        String numberPart = trimmed.substring(
                COMPLETED_PREFIX.length(),
                trimmed.length() - SUFFIX.length()
        );
        try {
            long seconds = Long.parseLong(numberPart);
            return seconds >= 0L ? seconds : -1L;
        } catch (NumberFormatException error) {
            return -1L;
        }
    }

    public static String formatDuration(long durationSeconds) {
        long safeSeconds = Math.max(0L, durationSeconds);
        long minutes = safeSeconds / 60L;
        long seconds = safeSeconds % 60L;
        return String.format(Locale.US, "%02d:%02d", minutes, seconds);
    }

    public static String formatBubbleText(Context context, String rawText) {
        if (isMissedCall(rawText)) {
            return context.getString(R.string.call_log_missed_bubble);
        }
        long duration = parseCompletedDurationSeconds(rawText);
        if (duration >= 0L) {
            return context.getString(
                    R.string.call_log_completed_bubble,
                    formatDuration(duration)
            );
        }
        return rawText == null ? "" : rawText;
    }

    public static String formatInboxPreview(Context context, String rawText) {
        if (isMissedCall(rawText)) {
            return context.getString(R.string.call_log_missed_preview);
        }
        long duration = parseCompletedDurationSeconds(rawText);
        if (duration >= 0L) {
            return context.getString(
                    R.string.call_log_completed_preview,
                    formatDuration(duration)
            );
        }
        return rawText == null ? "" : rawText;
    }
}
