package vn.edu.course.chat.session;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

public final class AppPreferences {
    private static final String PREFERENCES_NAME = "app_preferences";
    private static final String KEY_DARK_MODE = "dark_mode";
    private static final String KEY_DARK_MODE_SET = "dark_mode_set";
    private static final String KEY_LANGUAGE_TAG = "language_tag";
    private static final String KEY_READ_RECEIPTS = "read_receipts_enabled";
    private static final String KEY_NOTIFICATIONS = "notifications_enabled";
    private static final String KEY_NOTIFICATION_SOUND = "notification_sound_mode";
    private static final String KEY_SHOW_ACTIVITY = "show_activity_enabled";
    private static final String KEY_CHAT_THEME_PREFIX = "chat_theme_";

    public static final String LANGUAGE_SYSTEM = "";
    public static final String LANGUAGE_VI = "vi";
    public static final String LANGUAGE_EN = "en";
    public static final String SOUND_DEFAULT = "default";
    public static final String SOUND_SILENT = "silent";

    private final SharedPreferences preferences;

    public AppPreferences(Context context) {
        preferences = context.getApplicationContext().getSharedPreferences(
                PREFERENCES_NAME,
                Context.MODE_PRIVATE
        );
    }

    public boolean isDarkModeEnabled() {
        return preferences.getBoolean(KEY_DARK_MODE, false);
    }

    public boolean hasDarkModePreference() {
        return preferences.getBoolean(KEY_DARK_MODE_SET, false);
    }

    public void setDarkModeEnabled(boolean enabled) {
        preferences.edit()
                .putBoolean(KEY_DARK_MODE, enabled)
                .putBoolean(KEY_DARK_MODE_SET, true)
                .apply();
        AppCompatDelegate.setDefaultNightMode(enabled
                ? AppCompatDelegate.MODE_NIGHT_YES
                : AppCompatDelegate.MODE_NIGHT_NO);
    }

    public String getLanguageTag() {
        return preferences.getString(KEY_LANGUAGE_TAG, LANGUAGE_SYSTEM);
    }

    public void setLanguageTag(String languageTag) {
        String normalized = normalizeLanguageTag(languageTag);
        preferences.edit()
                .putString(KEY_LANGUAGE_TAG, normalized)
                .apply();
        applyLanguage(normalized);
    }

    public boolean isReadReceiptsEnabled() {
        return preferences.getBoolean(KEY_READ_RECEIPTS, true);
    }

    public void setReadReceiptsEnabled(boolean enabled) {
        preferences.edit().putBoolean(KEY_READ_RECEIPTS, enabled).apply();
    }

    public boolean isNotificationsEnabled() {
        return preferences.getBoolean(KEY_NOTIFICATIONS, true);
    }

    public void setNotificationsEnabled(boolean enabled) {
        preferences.edit().putBoolean(KEY_NOTIFICATIONS, enabled).apply();
    }

    public String getNotificationSoundMode() {
        return preferences.getString(KEY_NOTIFICATION_SOUND, SOUND_DEFAULT);
    }

    public void setNotificationSoundMode(String mode) {
        String normalized = SOUND_SILENT.equals(mode) ? SOUND_SILENT : SOUND_DEFAULT;
        preferences.edit().putString(KEY_NOTIFICATION_SOUND, normalized).apply();
    }

    public boolean shouldPlayNotificationSound() {
        return isNotificationsEnabled() && !SOUND_SILENT.equals(getNotificationSoundMode());
    }

    public boolean isShowActivityEnabled() {
        return preferences.getBoolean(KEY_SHOW_ACTIVITY, true);
    }

    public void setShowActivityEnabled(boolean enabled) {
        preferences.edit().putBoolean(KEY_SHOW_ACTIVITY, enabled).apply();
    }

    public String getChatThemeId(String conversationId) {
        if (conversationId == null || conversationId.trim().isEmpty()) {
            return "default";
        }
        return preferences.getString(KEY_CHAT_THEME_PREFIX + conversationId, "default");
    }

    public void setChatThemeId(String conversationId, String themeId) {
        if (conversationId == null || conversationId.trim().isEmpty()) {
            return;
        }
        String value = themeId == null ? "default" : themeId;
        preferences.edit().putString(KEY_CHAT_THEME_PREFIX + conversationId, value).apply();
    }

    public void applySavedSettings() {
        if (hasDarkModePreference()) {
            AppCompatDelegate.setDefaultNightMode(isDarkModeEnabled()
                    ? AppCompatDelegate.MODE_NIGHT_YES
                    : AppCompatDelegate.MODE_NIGHT_NO);
        }
        String languageTag = getLanguageTag();
        if (!languageTag.isEmpty()) {
            applyLanguage(languageTag);
        }
    }

    public static String normalizeLanguageTag(String languageTag) {
        if (LANGUAGE_VI.equals(languageTag)) {
            return LANGUAGE_VI;
        }
        if (LANGUAGE_EN.equals(languageTag)) {
            return LANGUAGE_EN;
        }
        return LANGUAGE_SYSTEM;
    }

    private static void applyLanguage(String languageTag) {
        LocaleListCompat locales = languageTag.isEmpty()
                ? LocaleListCompat.getEmptyLocaleList()
                : LocaleListCompat.forLanguageTags(languageTag);
        AppCompatDelegate.setApplicationLocales(locales);
    }
}
