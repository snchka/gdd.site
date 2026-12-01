package gdd.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.Date;

@Service
public class JwtService {

    private static final String ISSUER = "gdd-api";

    private final SecretKey key;
    private final JwtParser parser;
    private final long ttlSeconds;

    public JwtService(@Value("${app.jwt.secret-base64}") String secretBase64,
                      @Value("${app.jwt.ttl-seconds:3600}") long ttlSeconds) {
        if (ttlSeconds <= 0) {
            throw new IllegalArgumentException("app.jwt.ttl-seconds должен быть положительным");
        }
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secretBase64));
        this.parser = Jwts.parser().verifyWith(key).requireIssuer(ISSUER).build();
        this.ttlSeconds = ttlSeconds;
    }

    public String issue(String username) {
        Instant now = Instant.now();
        return Jwts.builder()
                .issuer(ISSUER)
                .subject(username)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(ttlSeconds)))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    public String readUsername(String token) {
        Claims claims = parser.parseSignedClaims(token).getPayload();
        String username = claims.getSubject();
        if (username == null || username.isBlank() || claims.getExpiration() == null) {
            throw new MalformedJwtException("JWT должен содержать sub и exp");
        }
        return username;
    }
}
