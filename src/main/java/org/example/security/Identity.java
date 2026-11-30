package org.example.security;
import org.example.common.ApiException;

import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;

public final class Identity {
    private Identity() {}
    public static UUID user(Jwt jwt) {
        try {
            if (jwt == null || jwt.getSubject() == null) throw new IllegalArgumentException();
            return UUID.fromString(jwt.getSubject());
        } catch (IllegalArgumentException ex) {
            throw ApiException.problem(HttpStatus.UNAUTHORIZED, "INVALID_USER", "Invalid account identifier.");
        }
    }
}
