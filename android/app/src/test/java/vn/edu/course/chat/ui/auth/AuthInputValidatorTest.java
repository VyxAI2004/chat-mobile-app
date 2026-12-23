package vn.edu.course.chat.ui.auth;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class AuthInputValidatorTest {
    @Test
    public void normalizesPhoneSeparators() {
        assertEquals("+84912345678", AuthInputValidator.normalizePhone(" +84 912-345.678 "));
        assertEquals("", AuthInputValidator.normalizePhone(null));
    }

    @Test
    public void validatesPhoneLengthAndDigits() {
        assertTrue(AuthInputValidator.isValidPhone("0912345678"));
        assertTrue(AuthInputValidator.isValidPhone("+84 912 345 678"));
        assertFalse(AuthInputValidator.isValidPhone("12345"));
        assertFalse(AuthInputValidator.isValidPhone("0912abc678"));
    }

    @Test
    public void validatesRegisterPasswordLength() {
        assertTrue(AuthInputValidator.isValidRegisterPassword("secret123"));
        assertFalse(AuthInputValidator.isValidRegisterPassword("short"));
        assertFalse(AuthInputValidator.isValidRegisterPassword("       "));
        assertFalse(AuthInputValidator.isValidRegisterPassword(null));
    }

    @Test
    public void validatesDisplayName() {
        assertTrue(AuthInputValidator.isValidDisplayName("Minh Anh"));
        assertFalse(AuthInputValidator.isValidDisplayName("   "));
        assertFalse(AuthInputValidator.isValidDisplayName(null));
    }
}
