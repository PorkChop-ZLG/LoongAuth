package com.zonlong.loongauth;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PasswordsTest {
    @Test void isolatedCredentialsUseIndependentSaltsAndPreserveUnicode() {
        String example = "測試-only 🔑";
        String a = Passwords.hash(example);
        assertNotEquals(a,Passwords.hash(example));
        assertFalse(a.contains(example));
        assertTrue(Passwords.matches(example,a));
        assertFalse(Passwords.matches(example.stripTrailing()+"!",a));
    }
    @Test void malformedRecordsAreErrors() {
        assertThrows(IllegalStateException.class, () -> Passwords.matches("x",""));
        assertThrows(IllegalStateException.class, () -> Passwords.matches("x","$argon2id$v=19$m=19456,t=2,p=1$bad"));
    }
    @Test void tokensAreCommandSafe() {
        assertTrue(Passwords.token().matches("[0-9A-Za-z_-]{24}"));
        assertNotEquals(Passwords.token(),Passwords.token());
    }
}
