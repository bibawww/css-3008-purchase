package com.css.purchase.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.security.oauth2.jwt.JwtException;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** No web layer, no Spring context: sign a token, read it back. */
class TokenServiceTest {

    private static final String SECRET = "test-secret-with-at-least-32-bytes-ok!";

    private final SecretKey key = new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    private final JwtProperties props = new JwtProperties(SECRET, "css-3008-purchase", Duration.ofMinutes(15));
    private final TokenService tokens = new TokenService(new NimbusJwtEncoder(new ImmutableSecret<>(key)), props);

    private JwtDecoder decoder(String issuer, SecretKey withKey) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(withKey).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(issuer));
        return decoder;
    }

    @Test
    void issuedTokenCanBeDecoded() {
        String token = tokens.issue("manager", List.of("MANAGER"));

        Jwt jwt = decoder("css-3008-purchase", key).decode(token);

        assertEquals("manager", jwt.getSubject());
        assertEquals("css-3008-purchase", jwt.getClaimAsString("iss"));
        assertEquals(List.of("MANAGER"), jwt.getClaimAsStringList("roles"));
        assertFalse(jwt.getClaimAsStringList("roles").get(0).startsWith("ROLE_"));
        assertTrue(jwt.getExpiresAt().isAfter(Instant.now()));
        assertEquals(900, tokens.expiresInSeconds());
    }

    @Test
    void tokenFromAnotherIssuerIsRejected() {
        String token = tokens.issue("manager", List.of("MANAGER"));

        assertThrows(JwtException.class, () -> decoder("helpdesk", key).decode(token));
    }

    @Test
    void tokenSignedWithAnotherSecretIsRejected() {
        String token = tokens.issue("manager", List.of("MANAGER"));
        SecretKey other = new SecretKeySpec(
                "another-secret-with-32-bytes-or-more!!".getBytes(StandardCharsets.UTF_8), "HmacSHA256");

        assertThrows(JwtException.class, () -> decoder("css-3008-purchase", other).decode(token));
    }

    @Test
    void shortSecretFailsAtStartup() {
        JwtConfig config = new JwtConfig();
        JwtProperties shortSecret = new JwtProperties("secret", "css-3008-purchase", Duration.ofMinutes(15));

        assertThrows(IllegalStateException.class, () -> config.jwtKey(shortSecret));
    }
}
