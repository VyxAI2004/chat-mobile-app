package vn.edu.course.chat.ui.chat;

import androidx.annotation.DrawableRes;
import androidx.annotation.StringRes;

import vn.edu.course.chat.R;

public enum ChatTheme {
    DEFAULT(
            "default",
            R.string.chat_theme_default,
            0,
            R.drawable.bg_message_outgoing,
            R.drawable.bg_message_incoming,
            0,
            0,
            0,
            0,
            0,
            0,
            0
    ),
    PINK(
            "pink",
            R.string.chat_theme_pink,
            R.drawable.bg_chat_theme_pink,
            R.drawable.bg_message_outgoing_pink,
            R.drawable.bg_message_incoming_pink,
            0xFFFFF7FA,
            0xFFFFF7FA,
            0xFFDB2777,
            0xFF4A152C,
            0xFF9D174D,
            0xFFFFFFFF,
            0xFF4A152C
    ),
    GREEN(
            "green",
            R.string.chat_theme_green,
            R.drawable.bg_chat_theme_green,
            R.drawable.bg_message_outgoing_green,
            R.drawable.bg_message_incoming_green,
            0xFFF7FEF9,
            0xFFF7FEF9,
            0xFF16A34A,
            0xFF14532D,
            0xFF166534,
            0xFFFFFFFF,
            0xFF14532D
    ),
    YELLOW(
            "yellow",
            R.string.chat_theme_yellow,
            R.drawable.bg_chat_theme_yellow,
            R.drawable.bg_message_outgoing_yellow,
            R.drawable.bg_message_incoming_yellow,
            0xFFFFFDF2,
            0xFFFFFDF2,
            0xFFD97706,
            0xFF451A03,
            0xFF92400E,
            0xFFFFFFFF,
            0xFF451A03
    );

    public final String id;
    @StringRes
    public final int labelResId;
    @DrawableRes
    public final int backgroundDrawableResId;
    @DrawableRes
    public final int outgoingBubbleResId;
    @DrawableRes
    public final int incomingBubbleResId;
    public final int headerBackgroundColor;
    public final int composerBackgroundColor;
    public final int accentColor;
    public final int primaryTextColor;
    public final int secondaryTextColor;
    public final int outgoingTextColor;
    public final int incomingTextColor;

    ChatTheme(
            String id,
            @StringRes int labelResId,
            @DrawableRes int backgroundDrawableResId,
            @DrawableRes int outgoingBubbleResId,
            @DrawableRes int incomingBubbleResId,
            int headerBackgroundColor,
            int composerBackgroundColor,
            int accentColor,
            int primaryTextColor,
            int secondaryTextColor,
            int outgoingTextColor,
            int incomingTextColor
    ) {
        this.id = id;
        this.labelResId = labelResId;
        this.backgroundDrawableResId = backgroundDrawableResId;
        this.outgoingBubbleResId = outgoingBubbleResId;
        this.incomingBubbleResId = incomingBubbleResId;
        this.headerBackgroundColor = headerBackgroundColor;
        this.composerBackgroundColor = composerBackgroundColor;
        this.accentColor = accentColor;
        this.primaryTextColor = primaryTextColor;
        this.secondaryTextColor = secondaryTextColor;
        this.outgoingTextColor = outgoingTextColor;
        this.incomingTextColor = incomingTextColor;
    }

    public boolean isCustom() {
        return this != DEFAULT;
    }

    public static ChatTheme fromId(String id) {
        if (id != null) {
            for (ChatTheme theme : values()) {
                if (theme.id.equals(id)) {
                    return theme;
                }
            }
        }
        return DEFAULT;
    }
}
