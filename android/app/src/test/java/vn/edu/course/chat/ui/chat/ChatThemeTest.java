package vn.edu.course.chat.ui.chat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ChatThemeTest {
    @Test
    public void resolvesKnownThemeIdsAndFallsBackToDefault() {
        assertEquals(ChatTheme.DEFAULT, ChatTheme.fromId(null));
        assertEquals(ChatTheme.DEFAULT, ChatTheme.fromId("unknown"));
        assertEquals(ChatTheme.DEFAULT, ChatTheme.fromId("default"));
        assertEquals(ChatTheme.PINK, ChatTheme.fromId("pink"));
        assertEquals(ChatTheme.GREEN, ChatTheme.fromId("green"));
        assertEquals(ChatTheme.YELLOW, ChatTheme.fromId("yellow"));
    }

    @Test
    public void distinguishesCustomThemesFromDefault() {
        assertFalse(ChatTheme.DEFAULT.isCustom());
        assertTrue(ChatTheme.PINK.isCustom());
        assertTrue(ChatTheme.GREEN.isCustom());
        assertTrue(ChatTheme.YELLOW.isCustom());
    }
}
