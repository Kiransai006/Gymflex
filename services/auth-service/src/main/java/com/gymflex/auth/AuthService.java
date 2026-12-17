package com.gymflex.auth;

import com.gymflex.auth.domain.LockoutPolicy;
import com.gymflex.auth.domain.PasswordRules;
import com.gymflex.common.ApiException;
import com.gymflex.common.Hashing;
import com.gymflex.common.SecuritySupport;
import io.micrometer.core.instrument.MeterRegistry;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    public record Profile(UUID id, String email, String fullName, Role role) {}
    public record Session(String accessToken, long expiresInSeconds, String refreshToken, Profile user) {}

    private final UserRepository users;
    private final RefreshTokenRepository tokens;
    private final PasswordEncoder passwords;
    private final JwtEncoder jwt;
    private final MeterRegistry metrics;
    private final Duration accessTtl;
    private final Duration refreshTtl;
    private final SecureRandom random = new SecureRandom();
    private final String dummyHash;

    AuthService(UserRepository users, RefreshTokenRepository tokens, PasswordEncoder passwords, JwtEncoder jwt,
                MeterRegistry metrics,
                @Value("${gymflex.jwt.access-ttl}") Duration accessTtl,
                @Value("${gymflex.jwt.refresh-ttl}") Duration refreshTtl) {
        this.users = users;
        this.tokens = tokens;
        this.passwords = passwords;
        this.jwt = jwt;
        this.metrics = metrics;
        this.accessTtl = accessTtl;
        this.refreshTtl = refreshTtl;
        this.dummyHash = passwords.encode(UUID.randomUUID().toString());
    }

    @Transactional
    public Profile register(String email, String password, String fullName, String phone, Role role) {
        if (role == Role.ADMIN) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ROLE_NOT_ALLOWED", "This role cannot be self-registered");
        }
        if (!PasswordRules.isAcceptable(password)) {
            throw ApiException.badRequest("WEAK_PASSWORD", "Use at least 12 characters (maximum 72 bytes)");
        }
        String normalised = email.trim().toLowerCase(java.util.Locale.ROOT);
        if (users.existsByEmailIgnoreCase(normalised)) {
            throw ApiException.conflict("EMAIL_IN_USE", "An account with this email already exists");
        }
        User user = users.save(new User(UUID.randomUUID(), normalised, passwords.encode(password),
                fullName.trim(), phone, role));
        return profile(user);
    }

    /** noRollbackFor: the failure counter must be committed even though the request fails. */
    @Transactional(noRollbackFor = ApiException.class)
    public Session login(String email, String password) {
        Instant now = Instant.now();
        User user = users.findForLogin(email.trim()).orElse(null);
        if (user == null) {
            passwords.matches(password, dummyHash);   // similar timing for unknown accounts
            throw badCredentials();
        }
        if (LockoutPolicy.isLocked(user.lockState(), now) || !user.isActive()) {
            throw badCredentials();
        }
        if (!passwords.matches(password, user.getPasswordHash())) {
            user.apply(LockoutPolicy.afterFailure(user.lockState(), now));
            log.warn("Failed login for user {}", user.getId());
            throw badCredentials();
        }
        user.apply(LockoutPolicy.afterSuccess());
        return openSession(user, UUID.randomUUID());
    }

    /** Rotation: each refresh token works once. Reuse means it leaked, so the whole family is revoked. */
    @Transactional(noRollbackFor = ApiException.class)
    public Session refresh(String presented) {
        RefreshToken token = tokens.findForRotation(Hashing.sha256(presented)).orElseThrow(AuthService::badSession);
        if (token.isRevoked()) {
            tokens.revokeFamily(token.getFamilyId(), Instant.now());
            log.warn("Refresh token reuse detected for user {}", token.getUserId());
            throw badSession();
        }
        if (token.getExpiresAt().isBefore(Instant.now())) {
            throw badSession();
        }
        User user = users.findById(token.getUserId()).filter(User::isActive).orElseThrow(AuthService::badSession);
        token.revoke();
        return openSession(user, token.getFamilyId());
    }

    @Transactional
    public void logout(String presented) {
        tokens.findForRotation(Hashing.sha256(presented))
                .ifPresent(t -> tokens.revokeFamily(t.getFamilyId(), Instant.now()));
    }

    @Transactional(readOnly = true)
    public Profile me(UUID id) {
        return users.findById(id).map(AuthService::profile).orElseThrow(() -> ApiException.notFound("User"));
    }

    private Session openSession(User user, UUID family) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(SecuritySupport.ISSUER)
                .subject(user.getId().toString())
                .issuedAt(now)
                .expiresAt(now.plus(accessTtl))
                .id(UUID.randomUUID().toString())
                .claim("role", user.getRole().name())
                .build();
        String access = jwt.encode(JwtEncoderParameters.from(
                JwsHeader.with(SignatureAlgorithm.RS256).build(), claims)).getTokenValue();
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String refresh = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        tokens.save(new RefreshToken(user.getId(), family, Hashing.sha256(refresh), now.plus(refreshTtl)));
        metrics.counter("gymflex.auth.sessions", "role", user.getRole().name()).increment();
        return new Session(access, accessTtl.toSeconds(), refresh, profile(user));
    }

    private static Profile profile(User u) {
        return new Profile(u.getId(), u.getEmail(), u.getFullName(), u.getRole());
    }
    private static ApiException badCredentials() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "BAD_CREDENTIALS", "Email or password is incorrect, or the account is temporarily locked");
    }
    private static ApiException badSession() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "SESSION_EXPIRED", "Please log in again");
    }
}
