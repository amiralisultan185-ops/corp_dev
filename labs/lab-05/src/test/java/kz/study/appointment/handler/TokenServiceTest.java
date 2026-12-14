package kz.study.appointment.handler;

import kz.study.appointment.config.JwtConfig;
import kz.study.appointment.config.JwtProperties;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

// No web layer, application context, or database. Real signing and decoding.
class TokenServiceTest {
    private static final String TEST_SECRET = "test-only-appointment-key-of-at-least-32-bytes";
    private final JwtProperties properties = new JwtProperties("appointment", TEST_SECRET);
    private final SecretKeySpec key = new SecretKeySpec(TEST_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    private final JwtEncoder encoder = new JwtConfig().jwtEncoder(key);
    private final JwtDecoder decoder = new JwtConfig().jwtDecoder(key, properties);

    @Test
    void issuedHs256TokenContainsOnlyIdentityRolesAnd15MinuteLifetime() {
        Instant now = Instant.now().truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
        TokenService tokens = new TokenService(encoder, properties, Clock.fixed(now, java.time.ZoneOffset.UTC));
        var user = UsernamePasswordAuthenticationToken.authenticated("employee", "not-a-claim",
                List.of(new SimpleGrantedAuthority("ROLE_STAFF")));

        Jwt decoded = decoder.decode(tokens.issue(user));

        assertEquals("HS256", decoded.getHeaders().get("alg"));
        assertEquals("appointment", decoded.getClaimAsString("iss"));
        assertEquals("employee", decoded.getSubject());
        assertEquals(List.of("STAFF"), decoded.getClaimAsStringList("roles"));
        assertEquals(now, decoded.getIssuedAt());
        assertEquals(Duration.ofSeconds(900), Duration.between(decoded.getIssuedAt(), decoded.getExpiresAt()));
        assertTrue(decoded.getExpiresAt().isAfter(Instant.now()));
        assertEquals(java.util.Set.of("iss", "sub", "iat", "exp", "roles"), decoded.getClaims().keySet());
    }

    @Test
    void decoderRejectsAnotherIssuerAndExpiredToken() {
        assertThrows(JwtException.class, () -> decoder.decode(sign("helpdesk", Instant.now().plusSeconds(900))));
        assertThrows(JwtException.class, () -> decoder.decode(sign("appointment", Instant.now().minusSeconds(120))));
    }

    @Test
    void decoderRejectsAnotherSignatureAndMalformedInput() {
        var otherKey = new SecretKeySpec("different-test-only-key-at-least-32-bytes".getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        JwtDecoder otherDecoder = new JwtConfig().jwtDecoder(otherKey, properties);
        assertThrows(JwtException.class, () -> otherDecoder.decode(sign("appointment", Instant.now().plusSeconds(900))));
        assertThrows(JwtException.class, () -> decoder.decode("not.a.jwt"));
    }

    @Test
    void shortOrMissingSecretFailsBeforeAKeyCanBeCreated() {
        assertThrows(IllegalArgumentException.class, () -> new JwtProperties("appointment", "secret"));
        assertThrows(IllegalArgumentException.class, () -> new JwtProperties("appointment", null));
        assertFalse(properties.toString().contains(TEST_SECRET));
    }

    private String sign(String issuer, Instant expiration) {
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(),
                JwtClaimsSet.builder().issuer(issuer).subject("employee")
                        .issuedAt(Instant.now().minusSeconds(1000)).expiresAt(expiration)
                        .claim("roles", List.of("STAFF")).build())).getTokenValue();
    }
}
