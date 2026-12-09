
package cinematch.services;

import com.auth0.jwt.JWT;
import com.auth0.jwt.JWTVerifier;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.interfaces.DecodedJWT;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

public class JwtService {

    private static final String ISSUER = "cinematch-api";
    private static final long ACCESS_TOKEN_EXPIRATION = 15 * 60;

    private final Algorithm algorithm;
    private final JWTVerifier verifier;

    public JwtService() {
        String secret = System.getenv("JWT_SECRET");

        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException(
                    "Missing required environment variable: JWT_SECRET"
            );
        }

        if (secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException(
                    "JWT_SECRET must contain at least 32 bytes."
            );
        }

        this.algorithm = Algorithm.HMAC256(secret);

        this.verifier = JWT.require(algorithm)
                .withIssuer(ISSUER)
                .build();
    }

    public String generateToken(long userId, String role) {
        Instant now = Instant.now();

        return JWT.create()
                .withIssuer(ISSUER)
                .withSubject(String.valueOf(userId))
                .withClaim("role", role)
                .withIssuedAt(Date.from(now))
                .withExpiresAt(
                        Date.from(now.plusSeconds(ACCESS_TOKEN_EXPIRATION))
                )
                .sign(algorithm);
    }

    public TokenData verifyToken(String token) {
        DecodedJWT decoded = verifier.verify(token);

        return new TokenData(
                Long.parseLong(decoded.getSubject()),
                decoded.getClaim("role").asString()
        );
    }

    public record TokenData(long userId, String role) {
    }
}
