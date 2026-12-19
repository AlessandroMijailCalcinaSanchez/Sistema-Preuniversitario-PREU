package pe.preu.javaapp;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PasswordPolicyTest {
    @Test void acceptsSingleCharacterClasses() {
        for (String password : new String[]{"123456", "abcdef", "ABCDEF", "!!!!!!", "a1!a1!", "123456789012"})
            assertTrue(PasswordPolicy.isValid(password), password);
    }
    @Test void lengthLimitsAndUnicode() {
        assertFalse(PasswordPolicy.isValid(null));
        assertFalse(PasswordPolicy.isValid(""));
        assertFalse(PasswordPolicy.isValid("12345"));
        assertFalse(PasswordPolicy.isValid("      "));
        assertFalse(PasswordPolicy.isValid("a".repeat(129)));
        assertTrue(PasswordPolicy.isValid("a".repeat(128)));
        assertFalse(PasswordPolicy.isValid("😀".repeat(5)));
        assertTrue(PasswordPolicy.isValid("😀".repeat(6)));
    }
    @Test void cryptoRemainsUnchanged() {
        var hash=CoreCrypto.hashPassword("123456");
        assertTrue(CoreCrypto.verify("123456",hash));
        assertFalse(CoreCrypto.verify("123457",hash));
    }
}
