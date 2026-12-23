package vn.edu.course.chat.data.remote.dto;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.google.gson.Gson;
import com.google.gson.JsonObject;

import org.junit.Test;

public class RegisterRequestDtoTest {
    private final Gson gson = new Gson();

    @Test
    public void serializesRegisterFieldsWithSnakeCaseKeys() {
        RegisterRequestDto request = new RegisterRequestDto(
                "0912345678",
                "secret123",
                "Minh Anh"
        );

        JsonObject json = gson.toJsonTree(request).getAsJsonObject();

        assertEquals("0912345678", json.get("phone").getAsString());
        assertEquals("secret123", json.get("password").getAsString());
        assertEquals("Minh Anh", json.get("display_name").getAsString());
    }

    @Test
    public void serializesAudioMessageRequest() {
        CreateMessageRequestDto request = CreateMessageRequestDto.forAudio(
                "client-1",
                "media/voice.m4a",
                "voice.m4a",
                "audio/mp4",
                12500L
        );

        JsonObject json = gson.toJsonTree(request).getAsJsonObject();

        assertEquals("client-1", json.get("client_id").getAsString());
        assertEquals("AUDIO", json.get("type").getAsString());
        assertEquals("media/voice.m4a", json.get("media_url").getAsString());
        assertEquals(12500L, json.get("duration_ms").getAsLong());
        assertNull(json.get("latitude"));
    }

    @Test
    public void serializesLocationMessageRequest() {
        CreateMessageRequestDto request = CreateMessageRequestDto.forLocation(
                "client-2",
                10.7769,
                106.7009
        );

        JsonObject json = gson.toJsonTree(request).getAsJsonObject();

        assertEquals("client-2", json.get("client_id").getAsString());
        assertEquals("LOCATION", json.get("type").getAsString());
        assertEquals(10.7769, json.get("latitude").getAsDouble(), 0.0001);
        assertEquals(106.7009, json.get("longitude").getAsDouble(), 0.0001);
        assertNull(json.get("media_url"));
    }

    @Test
    public void serializesChangePasswordAndDeserializesPeerPhone() {
        ChangePasswordRequestDto request = new ChangePasswordRequestDto(
                "oldsecret123",
                "newsecret456"
        );
        JsonObject json = gson.toJsonTree(request).getAsJsonObject();
        assertEquals("oldsecret123", json.get("current_password").getAsString());
        assertEquals("newsecret456", json.get("new_password").getAsString());

        ConversationPeerDto peer = gson.fromJson(
                "{\"id\":\"u1\",\"phone\":\"0912345678\",\"display_name\":\"Minh Anh\"}",
                ConversationPeerDto.class
        );
        assertEquals("0912345678", peer.phone);
        assertEquals("Minh Anh", peer.displayName);
    }
}
