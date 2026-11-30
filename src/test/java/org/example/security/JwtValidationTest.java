package org.example.security;

import org.example.config.ConfigApi;
import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.*;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.*;
import static org.assertj.core.api.Assertions.*;

class JwtValidationTest {
    @Test
    void refusesToExposeSecretKeysInBrowserConfiguration() throws Exception {
        assertThat(new ConfigApi.Config("https://example.supabase.co", "sb_publishable_fixture").supabasePublishableKey())
                .isEqualTo("sb_publishable_fixture");
        assertThatThrownBy(() -> new ConfigApi.Config("https://example.supabase.co", "sb_secret_fixture"))
                .isInstanceOf(IllegalArgumentException.class);
        SignedJWT serviceRole = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256),
                new JWTClaimsSet.Builder().claim("role", "service_role").build());
        serviceRole.sign(new com.nimbusds.jose.crypto.MACSigner(new byte[32]));
        assertThatThrownBy(() -> new ConfigApi.Config("https://example.supabase.co", serviceRole.serialize()))
                .isInstanceOf(IllegalArgumentException.class);
        SignedJWT anon = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256),
                new JWTClaimsSet.Builder().claim("role", "anon").build());
        anon.sign(new com.nimbusds.jose.crypto.MACSigner(new byte[32]));
        assertThat(new ConfigApi.Config("https://example.supabase.co", anon.serialize()).supabasePublishableKey())
                .isEqualTo(anon.serialize());
    }

    @Test
    void validatesSignatureIssuerAudienceAndExpiry() throws Exception {
        RSAKey key = new RSAKeyGenerator(2048).keyID("test").generate();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/jwks", exchange -> {
            byte[] response = new JWKSet(key.toPublicJWK()).toString().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.start();
        try {
            JwtDecoder decoder = new SecurityConfig().jwtDecoder("https://issuer.example",
                    "http://127.0.0.1:" + server.getAddress().getPort() + "/jwks", "authenticated");
            assertThat(decoder.decode(token(key, "https://issuer.example", "authenticated", 300)).getSubject())
                    .isEqualTo("11111111-1111-1111-1111-111111111111");
            assertThatThrownBy(() -> decoder.decode(token(key, "https://wrong.example", "authenticated", 300)))
                    .isInstanceOf(JwtException.class);
            assertThatThrownBy(() -> decoder.decode(token(key, "https://issuer.example", "anon", 300)))
                    .isInstanceOf(JwtException.class);
            assertThatThrownBy(() -> decoder.decode(token(key, "https://issuer.example", "authenticated", -300)))
                    .isInstanceOf(JwtException.class);
            RSAKey wrong = new RSAKeyGenerator(2048).keyID("test").generate();
            assertThatThrownBy(() -> decoder.decode(token(wrong, "https://issuer.example", "authenticated", 300)))
                    .isInstanceOf(JwtException.class);
        } finally {
            server.stop(0);
        }
    }

    private String token(RSAKey key, String issuer, String audience, int seconds) throws Exception {
        SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("test").build(),
                new JWTClaimsSet.Builder().issuer(issuer).audience(audience)
                        .subject("11111111-1111-1111-1111-111111111111")
                        .issueTime(Date.from(Instant.now().minusSeconds(600)))
                        .expirationTime(Date.from(Instant.now().plusSeconds(seconds))).build());
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }
}
