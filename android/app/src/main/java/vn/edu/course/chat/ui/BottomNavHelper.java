package vn.edu.course.chat.ui;

import android.app.Activity;
import android.content.Intent;

import com.google.android.material.bottomnavigation.BottomNavigationView;

import vn.edu.course.chat.R;
import vn.edu.course.chat.ui.inbox.MainActivity;
import vn.edu.course.chat.ui.inbox.UserSearchActivity;
import vn.edu.course.chat.ui.profile.UserProfileActivity;

public final class BottomNavHelper {
    private BottomNavHelper() {
    }

    public static void attach(
            Activity activity,
            BottomNavigationView navigationView,
            int checkedItemId
    ) {
        navigationView.setSelectedItemId(checkedItemId);
        navigationView.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == checkedItemId) {
                return true;
            }
            Intent intent = null;
            if (itemId == R.id.nav_chats) {
                intent = new Intent(activity, MainActivity.class);
            } else if (itemId == R.id.nav_contacts) {
                intent = new Intent(activity, UserSearchActivity.class);
            } else if (itemId == R.id.nav_profile) {
                intent = new Intent(activity, UserProfileActivity.class);
            }
            if (intent == null) {
                return false;
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP
                    | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            activity.startActivity(intent);
            return true;
        });
    }
}
