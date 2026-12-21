package vn.edu.course.chat.session;

import static org.junit.Assert.assertEquals;

import android.content.Context;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.UUID;

@RunWith(AndroidJUnit4.class)
public class TokenStoreTest {
    @Test
    public void tokenCanBeSavedReadAndCleared() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        TokenStore tokenStore = new TokenStore(context);
        String previousToken = tokenStore.getAccessToken();
        String testToken = "instrumentation-" + UUID.randomUUID();

        try {
            tokenStore.saveAccessToken(testToken);
            assertEquals(testToken, tokenStore.getAccessToken());
        } finally {
            if (previousToken == null) {
                tokenStore.clearAccessToken();
            } else {
                tokenStore.saveAccessToken(previousToken);
            }
        }

        assertEquals(previousToken, tokenStore.getAccessToken());
    }
}
