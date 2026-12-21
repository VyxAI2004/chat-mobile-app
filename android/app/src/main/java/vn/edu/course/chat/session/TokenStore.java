package vn.edu.course.chat.session;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.Key;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

public final class TokenStore {
    private static final String ANDROID_KEY_STORE = "AndroidKeyStore";
    private static final String KEY_ALIAS = "chat_access_token";
    private static final String PREFERENCES_NAME = "secure_session";
    private static final String ACCESS_TOKEN_KEY = "access_token";
    private static final int IV_LENGTH_BYTES = 12;
    private static final int GCM_TAG_LENGTH_BITS = 128;

    private final SharedPreferences preferences;

    public TokenStore(Context context) {
        preferences = context.getApplicationContext().getSharedPreferences(
                PREFERENCES_NAME,
                Context.MODE_PRIVATE
        );
    }

    public synchronized void saveAccessToken(String accessToken)
            throws GeneralSecurityException, IOException {
        if (accessToken == null || accessToken.trim().isEmpty()) {
            throw new IllegalArgumentException("Access token must not be empty.");
        }

        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey());
        byte[] iv = cipher.getIV();
        if (iv == null || iv.length != IV_LENGTH_BYTES) {
            throw new GeneralSecurityException("Unexpected AES-GCM initialization vector.");
        }

        byte[] encryptedToken = cipher.doFinal(accessToken.getBytes(StandardCharsets.UTF_8));
        byte[] payload = new byte[iv.length + encryptedToken.length];
        System.arraycopy(iv, 0, payload, 0, iv.length);
        System.arraycopy(encryptedToken, 0, payload, iv.length, encryptedToken.length);

        boolean saved = preferences.edit()
                .putString(ACCESS_TOKEN_KEY, Base64.encodeToString(payload, Base64.NO_WRAP))
                .commit();
        if (!saved) {
            throw new IOException("Unable to persist encrypted access token.");
        }
    }

    public synchronized String getAccessToken() throws GeneralSecurityException, IOException {
        String encodedPayload = preferences.getString(ACCESS_TOKEN_KEY, null);
        if (encodedPayload == null) {
            return null;
        }

        byte[] payload;
        try {
            payload = Base64.decode(encodedPayload, Base64.NO_WRAP);
        } catch (IllegalArgumentException error) {
            throw new IOException("Stored access token data is invalid.", error);
        }
        if (payload.length <= IV_LENGTH_BYTES) {
            throw new GeneralSecurityException("Stored access token data is incomplete.");
        }

        byte[] iv = new byte[IV_LENGTH_BYTES];
        byte[] encryptedToken = new byte[payload.length - IV_LENGTH_BYTES];
        System.arraycopy(payload, 0, iv, 0, iv.length);
        System.arraycopy(payload, iv.length, encryptedToken, 0, encryptedToken.length);

        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(
                Cipher.DECRYPT_MODE,
                getOrCreateSecretKey(),
                new GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv)
        );
        return new String(cipher.doFinal(encryptedToken), StandardCharsets.UTF_8);
    }

    public synchronized void clearAccessToken() throws IOException {
        if (!preferences.edit().remove(ACCESS_TOKEN_KEY).commit()) {
            throw new IOException("Unable to clear stored access token.");
        }
    }

    private SecretKey getOrCreateSecretKey() throws GeneralSecurityException, IOException {
        KeyStore keyStore = KeyStore.getInstance(ANDROID_KEY_STORE);
        keyStore.load(null);

        Key existingKey = keyStore.getKey(KEY_ALIAS, null);
        if (existingKey != null) {
            if (existingKey instanceof SecretKey) {
                return (SecretKey) existingKey;
            }
            throw new GeneralSecurityException("Stored token key has an unexpected type.");
        }

        KeyGenerator keyGenerator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES,
                ANDROID_KEY_STORE
        );
        keyGenerator.init(new KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT
        )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build());
        return keyGenerator.generateKey();
    }
}
