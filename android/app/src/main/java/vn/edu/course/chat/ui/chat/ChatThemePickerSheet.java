package vn.edu.course.chat.ui.chat;

import android.app.Activity;
import android.view.LayoutInflater;
import android.view.View;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.card.MaterialCardView;

import vn.edu.course.chat.ChatApp;
import vn.edu.course.chat.R;

public final class ChatThemePickerSheet {
    public interface OnThemeSelectedListener {
        void onThemeSelected(ChatTheme theme);
    }

    private ChatThemePickerSheet() {
    }

    public static void show(
            Activity activity,
            String conversationId,
            OnThemeSelectedListener listener
    ) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
            return;
        }
        BottomSheetDialog dialog = new BottomSheetDialog(activity);
        View content = LayoutInflater.from(activity)
                .inflate(R.layout.sheet_chat_theme_picker, null, false);
        dialog.setContentView(content);

        ChatApp app = (ChatApp) activity.getApplication();
        ChatTheme currentTheme = ChatTheme.fromId(
                app.getAppPreferences().getChatThemeId(conversationId)
        );
        int selectedStrokePx = Math.round(3 * activity.getResources().getDisplayMetrics().density);

        MaterialCardView pinkCard = content.findViewById(R.id.theme_card_pink);
        MaterialCardView greenCard = content.findViewById(R.id.theme_card_green);
        MaterialCardView yellowCard = content.findViewById(R.id.theme_card_yellow);

        if (currentTheme == ChatTheme.PINK) {
            pinkCard.setStrokeColor(ChatTheme.PINK.accentColor);
            pinkCard.setStrokeWidth(selectedStrokePx);
        } else if (currentTheme == ChatTheme.GREEN) {
            greenCard.setStrokeColor(ChatTheme.GREEN.accentColor);
            greenCard.setStrokeWidth(selectedStrokePx);
        } else if (currentTheme == ChatTheme.YELLOW) {
            yellowCard.setStrokeColor(ChatTheme.YELLOW.accentColor);
            yellowCard.setStrokeWidth(selectedStrokePx);
        }

        pinkCard.setOnClickListener(view -> selectTheme(app, conversationId, ChatTheme.PINK, dialog, listener));
        greenCard.setOnClickListener(view -> selectTheme(app, conversationId, ChatTheme.GREEN, dialog, listener));
        yellowCard.setOnClickListener(view -> selectTheme(app, conversationId, ChatTheme.YELLOW, dialog, listener));
        content.findViewById(R.id.theme_card_default).setOnClickListener(view ->
                selectTheme(app, conversationId, ChatTheme.DEFAULT, dialog, listener));

        dialog.show();
    }

    private static void selectTheme(
            ChatApp app,
            String conversationId,
            ChatTheme theme,
            BottomSheetDialog dialog,
            OnThemeSelectedListener listener
    ) {
        app.getAppPreferences().setChatThemeId(conversationId, theme.id);
        dialog.dismiss();
        if (listener != null) {
            listener.onThemeSelected(theme);
        }
    }
}
