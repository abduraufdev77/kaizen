package org.example.erp.modules.identity.infrastructure;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.example.erp.modules.identity.application.contracts.TokenService;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Optional;

class JwtTokenService implements TokenService {
    static final String VERSION_CLAIM = "ver";

    private final SecretKey key;
    private final long ttlMs;

    JwtTokenService(String secret, long ttlHours) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.ttlMs = ttlHours * 3_600_000L;
    }

    @Override
    public String issue(String username, int version) {
        long now = System.currentTimeMillis();
        return Jwts.builder().subject(username).claim(VERSION_CLAIM, version)
                .issuedAt(new Date(now)).expiration(new Date(now + ttlMs)).signWith(key).compact();
    }

    /**
     * Tokens issued before versions were added carry none. They were issued while every user was at version 0, so they are
     * read as version 0: a deploy doesn't log anyone out, and a later password change still ends them.
     */
    @Override
    public Optional<TokenClaims> parse(String token) {
        try {
            Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
            Integer version = claims.get(VERSION_CLAIM, Integer.class);
            return Optional.of(new TokenClaims(claims.getSubject(), version == null ? 0 : version));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
