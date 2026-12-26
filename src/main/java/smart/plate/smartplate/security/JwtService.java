package smart.plate.smartplate.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Collection;
import java.util.Date;
import java.util.Optional;
import javax.crypto.SecretKey;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

    private static final int MIN_SECRET_BYTES = 16;

    private final SecretKey key;
    private final long expirationMinutes;

    public JwtService(@Value("${smartplate.jwt.secret}") String secret,
                      @Value("${smartplate.jwt.expiration-minutes}") long expirationMinutes) {
        byte[] raw = secret == null ? new byte[0] : secret.getBytes(StandardCharsets.UTF_8);
        if (raw.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("smartplate.jwt.secret (variable d'environnement JWT_SECRET) doit contenir au moins "
                    + MIN_SECRET_BYTES + " caractères (32 ou plus recommandés) ; valeur actuelle : " + raw.length
                    + " caractères. Vérifier application.properties, application-local.properties et les variables d'environnement.");
        }
        // HS256 exige une clé de 256 bits : un secret plus court (16 à 31 caractères) est étiré par SHA-256.
        // Cela satisfait l'exigence technique mais n'ajoute pas d'entropie : en production, utiliser un secret long et aléatoire.
        byte[] keyBytes = raw;
        if (raw.length < 32) {
            LoggerFactory.getLogger(JwtService.class).warn(
                    "Secret JWT court ({} caractères) : acceptable en développement, à remplacer par 32 caractères ou plus en production", raw.length);
            keyBytes = sha256(raw);
        }
        this.key = Keys.hmacShaKeyFor(keyBytes);
        this.expirationMinutes = expirationMinutes;
    }

    public String generate(String email, Collection<String> roles) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(email)
                .claim("roles", roles)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(expirationMinutes * 60)))
                .signWith(key)
                .compact();
    }

    /** Retourne l'email contenu dans un jeton valide, sinon vide. */
    public Optional<String> extractEmail(String token) {
        try {
            Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
            return Optional.ofNullable(claims.getSubject());
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private static byte[] sha256(byte[] data) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(data);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
