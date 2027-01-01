package dev.agentpulse.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;

@Service
public class JwtService {
    public static final String ISSUER = "agent-pulse";
    /** The placeholder shipped in application.properties. Fine locally, refused anywhere else. */
    static final String PLACEHOLDER_SECRET = "change-me-change-me-change-me-change-me-0123456789";

    private final JwtEncoder encoder;
    private final Duration ttl;

    public JwtService(@Value("${agentpulse.jwt.secret}") String secret,
                      @Value("${agentpulse.jwt.ttl-minutes}") long ttlMinutes,
                      Environment env) {
        validateSecret(secret, env.acceptsProfiles(Profiles.of("dev", "test")));
        this.encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key(secret)));
        this.ttl = Duration.ofMinutes(ttlMinutes);
    }

    static void validateSecret(String secret, boolean localProfile) {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32)
            throw new IllegalStateException("JWT_SECRET must be at least 32 bytes");
        if (!localProfile && PLACEHOLDER_SECRET.equals(secret))
            throw new IllegalStateException("Refusing to start with the placeholder JWT secret: set the JWT_SECRET environment variable");
    }

    public static SecretKey key(String secret) {
        return new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    public String issue(UUID userId, String email) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER).subject(userId.toString()).claim("email", email)
                .issuedAt(now).expiresAt(now.plus(ttl)).build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }
}
