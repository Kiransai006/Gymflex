package com.gymflex.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

class SecuritySupportTest {
    @Test
    void roleConverterMapsJwtRoleToSpringAuthority() {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .subject(UUID.randomUUID().toString())
                .claim("role", "OWNER")
                .build();

        var authentication = SecuritySupport.roleConverter().convert(jwt);

        Set<String> authorities = authentication.getAuthorities().stream()
                .map(authority -> authority.getAuthority()).collect(Collectors.toSet());
        assertTrue(authorities.contains("ROLE_OWNER"));
        assertTrue(authorities.contains("FACTOR_BEARER"));
    }

    @Test
    void roleConverterLeavesAuthoritiesEmptyWhenRoleIsAbsent() {
        Jwt jwt = Jwt.withTokenValue("token").header("alg", "RS256").subject(UUID.randomUUID().toString()).build();

        assertFalse(SecuritySupport.roleConverter().convert(jwt).getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().startsWith("ROLE_")));
    }

    @Test
    void userIdParsesJwtSubjectAndRejectsMalformedSubjects() {
        UUID id = UUID.randomUUID();
        Jwt valid = Jwt.withTokenValue("token").header("alg", "RS256").subject(id.toString()).build();
        Jwt invalid = Jwt.withTokenValue("token").header("alg", "RS256").subject("not-a-uuid").build();

        assertEquals(id, SecuritySupport.userId(valid));
        assertThrows(IllegalArgumentException.class, () -> SecuritySupport.userId(invalid));
    }
}
