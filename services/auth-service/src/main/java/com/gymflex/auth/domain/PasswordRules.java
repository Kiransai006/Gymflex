package com.gymflex.auth.domain;

import java.nio.charset.StandardCharsets;

public final class PasswordRules {
    private PasswordRules() {}

    /** Length over composition rules. The upper bound is BCrypt's 72 BYTE limit (Telugu letters use 3 bytes). */
    public static boolean isAcceptable(String password) {
        return password != null
                && password.codePointCount(0, password.length()) >= 12
                && password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }
}
