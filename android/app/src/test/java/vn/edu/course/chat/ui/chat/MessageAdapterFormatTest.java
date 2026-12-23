package vn.edu.course.chat.ui.chat;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import vn.edu.course.chat.session.AppPreferences;

public class MessageAdapterFormatTest {
    @Test
    public void formatsAudioDurationInMinutesAndSeconds() {
        assertEquals("0:00", MessageAdapter.formatDurationMs(0L));
        assertEquals("0:09", MessageAdapter.formatDurationMs(9500L));
        assertEquals("1:05", MessageAdapter.formatDurationMs(65000L));
    }

    @Test
    public void normalizesSupportedLanguageTags() {
        assertEquals(AppPreferences.LANGUAGE_VI, AppPreferences.normalizeLanguageTag("vi"));
        assertEquals(AppPreferences.LANGUAGE_EN, AppPreferences.normalizeLanguageTag("en"));
        assertEquals(AppPreferences.LANGUAGE_SYSTEM, AppPreferences.normalizeLanguageTag("fr"));
        assertEquals(AppPreferences.LANGUAGE_SYSTEM, AppPreferences.normalizeLanguageTag(null));
    }
}
