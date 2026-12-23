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

    public static final String LANGUAGE_SYSTEM = "";
    public static final String LANGUAGE_VI = "vi";
    public static final String LANGUAGE_EN = "en";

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
