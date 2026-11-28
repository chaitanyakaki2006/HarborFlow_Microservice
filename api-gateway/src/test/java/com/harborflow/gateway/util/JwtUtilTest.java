package com.harborflow.gateway.util;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtUtilTest {

    private static final String SECRET = "HarborFlowSuperSecretKeyForJWTSigning_ChangeMe_32B!";

    @Test
    void validTokenReturnsClaims() {
        JwtUtil jwtUtil = new JwtUtil(SECRET);
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        String token = Jwts.builder()
                .setSubject("gateway-user")
                .claim("role", "GATE_STAFF")
                .setExpiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(key)
                .compact();

        var claims = jwtUtil.validateAndGetClaims(token);

        assertThat(claims.getSubject()).isEqualTo("gateway-user");
        assertThat(claims.get("role")).isEqualTo("GATE_STAFF");
    }

    @Test
    void invalidTokenIsRejected() {
        JwtUtil jwtUtil = new JwtUtil(SECRET);

        assertThatThrownBy(() -> jwtUtil.validateAndGetClaims("invalid.jwt.token"))
                .isInstanceOf(Exception.class);
    }

    @Test
    void expiredTokenIsRejected() {
        JwtUtil jwtUtil = new JwtUtil(SECRET);
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        String expiredToken = Jwts.builder()
                .setSubject("expired-user")
                .setExpiration(new Date(System.currentTimeMillis() - 60_000))
                .signWith(key)
                .compact();

        assertThatThrownBy(() -> jwtUtil.validateAndGetClaims(expiredToken))
                .isInstanceOf(Exception.class);
    }
}
