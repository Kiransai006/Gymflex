package com.gymflex.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.gymflex.common.ApiException;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
    @Mock UserRepository users;
    @Mock RefreshTokenRepository tokens;
    @Mock PasswordEncoder passwords;
    @Mock JwtEncoder jwt;

    private SimpleMeterRegistry metrics;
    private AuthService service;

    @BeforeEach
    void setUp() {
        when(passwords.encode(anyString())).thenReturn("dummy-hash");
        metrics = new SimpleMeterRegistry();
        service = new AuthService(users, tokens, passwords, jwt, metrics,
                Duration.ofMinutes(15), Duration.ofDays(30));
    }

    @Test
    void rejectsAdminSelfRegistration() {
        ApiException error = assertThrows(ApiException.class,
                () -> service.register("admin@example.test", "long-enough-password", "Admin", null, Role.ADMIN));

        assertEquals(HttpStatus.FORBIDDEN, error.status());
    }

    @Test
    void normalizesEmailBeforeCheckingAndSaving() {
        when(users.existsByEmailIgnoreCase("member@example.test")).thenReturn(false);
        when(users.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AuthService.Profile profile = service.register(" Member@Example.Test ", "long-enough-password",
                "Member Name", null, Role.CUSTOMER);

        assertEquals("member@example.test", profile.email());
        assertEquals(Role.CUSTOMER, profile.role());
        verify(users).existsByEmailIgnoreCase("member@example.test");
    }

    @Test
    void unknownLoginUsesDummyHashAndReturnsGenericUnauthorized() {
        when(users.findForLogin("nobody@example.test")).thenReturn(Optional.empty());
        when(passwords.matches("password", "dummy-hash")).thenReturn(false);

        ApiException error = assertThrows(ApiException.class,
                () -> service.login("nobody@example.test", "password"));

        assertEquals(HttpStatus.UNAUTHORIZED, error.status());
        assertEquals("BAD_CREDENTIALS", error.code());
        verify(passwords).matches("password", "dummy-hash");
    }

    @Test
    void failedPasswordIncrementsTheUserLockoutState() {
        User user = new User(UUID.randomUUID(), "member@example.test", "stored-hash", "Member", null, Role.CUSTOMER);
        when(users.findForLogin("member@example.test")).thenReturn(Optional.of(user));
        when(passwords.matches("wrong-password", "stored-hash")).thenReturn(false);

        assertThrows(ApiException.class, () -> service.login("member@example.test", "wrong-password"));

        assertEquals(1, user.lockState().failedAttempts());
    }

    @Test
    void successfulLoginCreatesAccessAndRefreshTokens() {
        UUID userId = UUID.randomUUID();
        User user = new User(userId, "member@example.test", "stored-hash", "Member", null, Role.CUSTOMER);
        when(users.findForLogin("member@example.test")).thenReturn(Optional.of(user));
        when(passwords.matches("correct-password", "stored-hash")).thenReturn(true);
        Instant issuedAt = Instant.now();
        when(jwt.encode(any(JwtEncoderParameters.class))).thenReturn(Jwt.withTokenValue("access-token")
                .header("alg", "RS256").subject(userId.toString()).issuedAt(issuedAt)
                .expiresAt(issuedAt.plusSeconds(900)).build());
        when(tokens.save(any(RefreshToken.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AuthService.Session session = service.login("member@example.test", "correct-password");

        assertEquals("access-token", session.accessToken());
        assertEquals(900, session.expiresInSeconds());
        assertFalse(session.refreshToken().isBlank());
        assertEquals(userId, session.user().id());
        ArgumentCaptor<RefreshToken> storedToken = ArgumentCaptor.forClass(RefreshToken.class);
        verify(tokens).save(storedToken.capture());
        assertEquals(userId, storedToken.getValue().getUserId());
        assertTrue(storedToken.getValue().getExpiresAt().isAfter(Instant.now()));
        assertNotNull(metrics.find("gymflex.auth.sessions").tag("role", "CUSTOMER").counter());
    }

    @Test
    void missingProfileReturnsNotFound() {
        UUID id = UUID.randomUUID();
        when(users.findById(id)).thenReturn(Optional.empty());

        ApiException error = assertThrows(ApiException.class, () -> service.me(id));

        assertEquals(HttpStatus.NOT_FOUND, error.status());
        assertEquals("NOT_FOUND", error.code());
    }
}
