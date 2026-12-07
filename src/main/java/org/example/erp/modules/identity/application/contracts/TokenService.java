package org.example.erp.modules.identity.application.contracts;

import java.util.Optional;

public interface TokenService {
    String issue(String username, int version);

    /** Empty when the token is forged, expired or malformed. */
    Optional<TokenClaims> parse(String token);

    record TokenClaims(String username, int version) {}
}
