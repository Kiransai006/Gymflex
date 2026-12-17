package com.gymflex.auth;

import com.gymflex.common.ApiException;
import com.gymflex.common.SecuritySupport;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Duration;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
class AuthController {
    private static final String COOKIE = "gf_refresh";

    record Register(@NotBlank @Email @Size(max = 254) String email,
                    @NotBlank String password,
                    @NotBlank @Size(max = 120) String fullName,
                    @Pattern(regexp = "^\\+?[0-9]{10,15}$") String phone,
                    @NotNull Role role) {}
    record Login(@NotBlank @Size(max = 254) String email, @NotBlank @Size(max = 200) String password) {}
    record TokenResponse(String accessToken, long expiresInSeconds, AuthService.Profile user) {}

    private final AuthService auth;
    private final RSAKey key;
    private final boolean secureCookie;
    private final Duration refreshTtl;

    AuthController(AuthService auth, RSAKey key,
                   @Value("${gymflex.cookie.secure}") boolean secureCookie,
                   @Value("${gymflex.jwt.refresh-ttl}") Duration refreshTtl) {
        this.auth = auth;
        this.key = key;
        this.secureCookie = secureCookie;
        this.refreshTtl = refreshTtl;
    }

    @PostMapping("/api/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    AuthService.Profile register(@Valid @RequestBody Register r) {
        return auth.register(r.email(), r.password(), r.fullName(), r.phone(), r.role());
    }

    @PostMapping("/api/auth/login")
    ResponseEntity<TokenResponse> login(@Valid @RequestBody Login r) {
        return respond(auth.login(r.email(), r.password()));
    }

    // X-Requested-With forces a CORS preflight cross-site: CSRF defence on top of SameSite=Strict.
    @PostMapping("/api/auth/refresh")
    ResponseEntity<TokenResponse> refresh(@CookieValue(name = COOKIE, required = false) String token,
                                          @RequestHeader("X-Requested-With") String requestedWith) {
        if (token == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "SESSION_EXPIRED", "Please log in again");
        }
        return respond(auth.refresh(token));
    }

    @PostMapping("/api/auth/logout")
    ResponseEntity<Void> logout(@CookieValue(name = COOKIE, required = false) String token,
                                @RequestHeader("X-Requested-With") String requestedWith) {
        if (token != null) {
            auth.logout(token);
        }
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO)).build();
    }

    @GetMapping("/api/auth/me")
    AuthService.Profile me(@AuthenticationPrincipal Jwt jwt) {
        return auth.me(SecuritySupport.userId(jwt));
    }

    @GetMapping("/.well-known/jwks.json")
    Map<String, Object> jwks() {
        return new JWKSet(key.toPublicJWK()).toJSONObject();
    }

    private ResponseEntity<TokenResponse> respond(AuthService.Session s) {
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie(s.refreshToken(), refreshTtl))
                .body(new TokenResponse(s.accessToken(), s.expiresInSeconds(), s.user()));
    }

    private String cookie(String value, Duration maxAge) {
        return ResponseCookie.from(COOKIE, value)
                .httpOnly(true).secure(secureCookie).sameSite("Strict").path("/api/auth").maxAge(maxAge)
                .build().toString();
    }
}
