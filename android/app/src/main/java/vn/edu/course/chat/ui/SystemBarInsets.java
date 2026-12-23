package vn.edu.course.chat.ui;

import android.view.View;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public final class SystemBarInsets {
    private SystemBarInsets() {
    }

    public static void applyTopInset(View view) {
        int basePaddingTop = view.getPaddingTop();
        ViewCompat.setOnApplyWindowInsetsListener(view, (target, windowInsets) -> {
            Insets statusBarInsets = windowInsets.getInsets(
                    WindowInsetsCompat.Type.statusBars()
            );
            target.setPadding(
                    target.getPaddingLeft(),
                    basePaddingTop + statusBarInsets.top,
                    target.getPaddingRight(),
                    target.getPaddingBottom()
            );
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(view);
    }

    public static void applyBottomInset(View view) {
        int basePaddingLeft = view.getPaddingLeft();
        int basePaddingTop = view.getPaddingTop();
        int basePaddingRight = view.getPaddingRight();
        int basePaddingBottom = view.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(view, (target, windowInsets) -> {
            Insets navigationBarInsets = windowInsets.getInsets(
                    WindowInsetsCompat.Type.navigationBars()
            );
            target.setPadding(
                    basePaddingLeft,
                    basePaddingTop,
                    basePaddingRight,
                    basePaddingBottom + navigationBarInsets.bottom
            );
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(view);
    }
}
