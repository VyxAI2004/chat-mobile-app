package vn.edu.course.chat.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;
import com.google.gson.JsonObject;

import org.junit.Test;

import vn.edu.course.chat.data.remote.dto.UpdateUserProfileRequestDto;

public class AvatarLoaderTest {
    @Test
    public void validatesExternalHttpAndInternalMediaUrls() {
        assertTrue(AvatarLoader.isValidAvatarUrl(null));
        assertTrue(AvatarLoader.isValidAvatarUrl("   "));
        assertTrue(AvatarLoader.isValidAvatarUrl("https://example.com/avatar.png"));
        assertTrue(AvatarLoader.isValidAvatarUrl("http://example.com/photo.jpg"));
        assertTrue(AvatarLoader.isValidAvatarUrl("media/123e4567-e89b-12d3-a456-426614174000.jpg"));
        assertFalse(AvatarLoader.isValidAvatarUrl("ftp://example.com/a.png"));
        assertFalse(AvatarLoader.isValidAvatarUrl("not-a-url"));
        assertFalse(AvatarLoader.isValidAvatarUrl("media/../../etc/passwd"));
    }

    @Test
    public void serializesAvatarUrlInProfileUpdateRequest() {
        UpdateUserProfileRequestDto request = new UpdateUserProfileRequestDto(
                "Minh Anh",
                "Online",
                "https://example.com/avatar.jpg"
        );
        JsonObject json = new Gson().toJsonTree(request).getAsJsonObject();

        assertEquals("Minh Anh", json.get("display_name").getAsString());
        assertEquals("Online", json.get("status_text").getAsString());
        assertEquals("https://example.com/avatar.jpg", json.get("avatar_url").getAsString());
    }
}
