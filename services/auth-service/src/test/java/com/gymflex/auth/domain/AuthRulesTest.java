package com.gymflex.auth.domain;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class AuthRulesTest {
    private final Instant now = Instant.parse("2030-01-01T00:00:00Z");

    @Test
    void locksOnFifthFailureAndUnlocksAfterWindow() {
        var s = new LockoutPolicy.State(0, null);
        for (int i = 0; i < 4; i++) {
            s = LockoutPolicy.afterFailure(s, now);
            assertFalse(LockoutPolicy.isLocked(s, now));
        }
        s = LockoutPolicy.afterFailure(s, now);
        assertTrue(LockoutPolicy.isLocked(s, now));
        assertFalse(LockoutPolicy.isLocked(s, now.plus(LockoutPolicy.LOCK_FOR)));
    }

    @Test
    void successResetsCounter() {
        assertEquals(new LockoutPolicy.State(0, null), LockoutPolicy.afterSuccess());
    }

    @Test
    void passwordLengthIsCheckedInCharactersAndBytes() {
        assertFalse(PasswordRules.isAcceptable("short"));
        assertTrue(PasswordRules.isAcceptable("long-enough-passphrase"));
        assertFalse(PasswordRules.isAcceptable("a".repeat(73)));
        assertFalse(PasswordRules.isAcceptable("భ".repeat(25))); // 75 bytes
        assertFalse(PasswordRules.isAcceptable(null));
    }
}
