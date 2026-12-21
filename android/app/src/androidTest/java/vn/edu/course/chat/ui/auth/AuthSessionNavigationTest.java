package vn.edu.course.chat.ui.auth;

import static org.junit.Assert.assertNotNull;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

import vn.edu.course.chat.session.TokenStore;
import vn.edu.course.chat.ui.inbox.MainActivity;

@RunWith(AndroidJUnit4.class)
public class AuthSessionNavigationTest {
    @Test
    public void savedSessionOpensInbox() throws Exception {
        Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        Context context = instrumentation.getTargetContext();
        TokenStore tokenStore = new TokenStore(context);
        String previousToken = tokenStore.getAccessToken();
        Instrumentation.ActivityMonitor inboxMonitor = instrumentation.addMonitor(
                MainActivity.class.getName(),
                null,
                false
        );

        try {
            tokenStore.saveAccessToken("instrumentation-session");
            context.startActivity(
                    new Intent(context, AuthActivity.class)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            );

            Activity inbox = inboxMonitor.waitForActivityWithTimeout(5000);
            assertNotNull("A saved session should open the inbox.", inbox);
            instrumentation.runOnMainSync(inbox::finish);
        } finally {
            instrumentation.removeMonitor(inboxMonitor);
            if (previousToken == null) {
                tokenStore.clearAccessToken();
            } else {
                tokenStore.saveAccessToken(previousToken);
            }
        }
    }
}
