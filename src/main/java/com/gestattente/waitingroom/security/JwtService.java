package com.gestattente.waitingroom.security;

import com.gestattente.waitingroom.common.enums.UserRole;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Émission et validation des access tokens JWT (stateless). Les refresh tokens sont opaques, voir SecureTokenGenerator. */
@Component
public class JwtService {

    private static final String CLAIM_ORGANIZATION_ID = "orgId";
    private static final String CLAIM_ROLE = "role";
    private static final String CLAIM_EMAIL = "email";

    private final SecretKey signingKey;
    private final long accessTokenExpirationMs;

    public JwtService(
            @Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.access-token-expiration-ms}") long accessTokenExpirationMs) {
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.accessTokenExpirationMs = accessTokenExpirationMs;
    }

    public String generateAccessToken(UUID userId, UUID organizationId, UserRole role, String email) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + accessTokenExpirationMs);
        var builder = Jwts.builder()
                .subject(userId.toString())
                .claim(CLAIM_ROLE, role.name())
                .claim(CLAIM_EMAIL, email)
                .issuedAt(now)
                .expiration(expiry);
        if (organizationId != null) {
            builder.claim(CLAIM_ORGANIZATION_ID, organizationId.toString());
        }
        return builder.signWith(signingKey).compact();
    }

    public long getAccessTokenExpirationSeconds() {
        return accessTokenExpirationMs / 1000;
    }

    /** @throws JwtException si le token est invalide, malformé ou expiré. */
    public Claims parseAndValidate(String token) {
        return Jwts.parser().verifyWith(signingKey).build().parseSignedClaims(token).getPayload();
    }

    public UUID extractUserId(Claims claims) {
        return UUID.fromString(claims.getSubject());
    }

    public UUID extractOrganizationId(Claims claims) {
        String orgId = claims.get(CLAIM_ORGANIZATION_ID, String.class);
        return orgId != null ? UUID.fromString(orgId) : null;
    }

    public UserRole extractRole(Claims claims) {
        return UserRole.valueOf(claims.get(CLAIM_ROLE, String.class));
    }
}
