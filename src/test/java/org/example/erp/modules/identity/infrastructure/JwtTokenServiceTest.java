package org.example.erp.modules.identity.infrastructure;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.example.erp.modules.identity.application.contracts.TokenService.TokenClaims;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class JwtTokenServiceTest {
    private static final String SECRET = "a-test-secret-that-is-at-least-32-bytes-long";
    private final JwtTokenService tokens = new JwtTokenService(SECRET, 1);

    @Test
    void aTokenCarriesTheUsernameAndVersion() {
        assertEquals(Optional.of(new TokenClaims("aziz", 3)), tokens.parse(tokens.issue("aziz", 3)));
    }

    @Test
    void aTokenIssuedBeforeVersionsExistedCountsAsVersionZero() {
        String legacy = Jwts.builder().subject("aziz").issuedAt(new Date()).expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8))).compact();

        assertEquals(Optional.of(new TokenClaims("aziz", 0)), tokens.parse(legacy));
    }

    @Test
    void aTokenSignedWithAnotherKeyIsRejected() {
        String forged = new JwtTokenService("another-secret-that-is-also-32-bytes-or-more", 1).issue("aziz", 0);

        assertEquals(Optional.empty(), tokens.parse(forged));
    }
}
