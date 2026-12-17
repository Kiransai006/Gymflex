package com.gymflex.auth.domain;

import java.time.Duration;
import java.time.Instant;

/** Brute-force protection: lock an account after repeated failures. */
public final class LockoutPolicy {
    public static final int MAX_ATTEMPTS = 5;
    public static final Duration LOCK_FOR = Duration.ofMinutes(15);

    private LockoutPolicy() {}

    public record State(int failedAttempts, Instant lockedUntil) {}

    public static boolean isLocked(State s, Instant now) {
        return s.lockedUntil() != null && now.isBefore(s.lockedUntil());
    }

    public static State afterFailure(State s, Instant now) {
        int attempts = s.failedAttempts() + 1;
        return attempts >= MAX_ATTEMPTS ? new State(0, now.plus(LOCK_FOR)) : new State(attempts, s.lockedUntil());
    }

    public static State afterSuccess() {
        return new State(0, null);
    }
}
