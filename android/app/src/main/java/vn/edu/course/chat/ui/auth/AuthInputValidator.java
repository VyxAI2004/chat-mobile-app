package vn.edu.course.chat.ui.auth;

import java.util.regex.Pattern;

public final class AuthInputValidator {
    private static final Pattern PHONE_PATTERN = Pattern.compile("^\\+?[0-9]{8,15}$");
    public static final int MIN_PASSWORD_LENGTH = 8;
    public static final int MAX_PASSWORD_LENGTH = 128;
    public static final int MAX_DISPLAY_NAME_LENGTH = 100;

    private AuthInputValidator() {
    }

    public static String normalizePhone(String rawPhone) {
        if (rawPhone == null) {
            return "";
        }
        return rawPhone.trim().replaceAll("[\\s.\\-]+", "");
    }

    public static boolean isValidPhone(String rawPhone) {
        String normalized = normalizePhone(rawPhone);
        return PHONE_PATTERN.matcher(normalized).matches();
    }

    public static boolean isValidRegisterPassword(String password) {
        if (password == null) {
            return false;
        }
        String trimmed = password.trim();
        return trimmed.length() >= MIN_PASSWORD_LENGTH
                && trimmed.length() <= MAX_PASSWORD_LENGTH;
    }

    public static boolean isValidDisplayName(String displayName) {
        if (displayName == null) {
            return false;
        }
        String trimmed = displayName.trim();
        return !trimmed.isEmpty() && trimmed.length() <= MAX_DISPLAY_NAME_LENGTH;
    }
}
