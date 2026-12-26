package smart.plate.smartplate.util;

import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.Optional;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Jeton du QR code : "identifiantOpaque.signature", où la signature est un HMAC-SHA256 de l'identifiant.
 * Le QR ne contient aucune donnée personnelle ; sans la clé on ne peut ni fabriquer ni modifier un jeton.
 * Limite connue : copier un QR existant reste possible (le QR seul ne prouve pas l'authenticité physique de la plaque).
 */
public final class QrTokenCodec {

    private static final String ALGORITHM = "HmacSHA256";
    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DECODER = Base64.getUrlDecoder();

    private final byte[] key;

    public QrTokenCodec(String secret) {
        if (secret == null || secret.length() < 32) {
            throw new IllegalArgumentException("Le secret des QR codes doit faire au moins 32 caractères");
        }
        this.key = secret.getBytes(StandardCharsets.UTF_8);
    }

    public String sign(String tokenId) {
        return tokenId + "." + ENCODER.encodeToString(hmac(tokenId));
    }

    /** Retourne l'identifiant opaque si la signature est valide, sinon vide. */
    public Optional<String> verify(String token) {
        if (token == null) {
            return Optional.empty();
        }
        int dot = token.lastIndexOf('.');
        if (dot <= 0 || dot == token.length() - 1) {
            return Optional.empty();
        }
        String tokenId = token.substring(0, dot);
        byte[] provided;
        try {
            provided = DECODER.decode(token.substring(dot + 1));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
        return MessageDigest.isEqual(hmac(tokenId), provided) ? Optional.of(tokenId) : Optional.empty();
    }

    /** Accepte un jeton seul ou l'URL complète lue dans le QR ("https://.../verify/<jeton>?x=y"). */
    public static String extractToken(String input) {
        if (input == null) {
            return "";
        }
        String value = input.trim();
        int marker = value.indexOf("/verify/");
        if (marker >= 0) {
            value = value.substring(marker + "/verify/".length());
        }
        int cut = value.length();
        for (char c : new char[] {'?', '#', '/'}) {
            int i = value.indexOf(c);
            if (i >= 0) {
                cut = Math.min(cut, i);
            }
        }
        return value.substring(0, cut);
    }

    private byte[] hmac(String data) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(key, ALGORITHM));
            return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new IllegalStateException(e);
        }
    }
}
