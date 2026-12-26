package smart.plate.smartplate.util;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class QrTokenCodecTest {

    private final QrTokenCodec codec = new QrTokenCodec("a-very-long-secret-key-for-tests-0123456789");
    private static final String ID = "Zm9vYmFyMTIzNDU2Nzg5MA";

    @Test
    void unJetonSigneEstAccepte() {
        assertEquals(ID, codec.verify(codec.sign(ID)).orElseThrow());
    }

    @Test
    void uneFausseSignatureEstRefusee() {
        assertTrue(codec.verify(ID + ".AAAA").isEmpty());
    }

    @Test
    void laSignatureDUnAutreIdentifiantEstRefusee() {
        String token = codec.sign(ID);
        assertTrue(codec.verify("autreId" + token.substring(token.indexOf('.'))).isEmpty());
    }

    @Test
    void unJetonModifieEstRefuse() {
        String token = codec.sign(ID);
        assertTrue(codec.verify(token.substring(0, token.length() - 1) + "x").isEmpty());
    }

    @Test
    void lesEntreesDegenereesSontRefusees() {
        assertTrue(codec.verify(null).isEmpty());
        assertTrue(codec.verify("").isEmpty());
        assertTrue(codec.verify("sans-point").isEmpty());
        assertTrue(codec.verify(".sig").isEmpty());
        assertTrue(codec.verify("id.").isEmpty());
        assertTrue(codec.verify("id.%%%").isEmpty());
    }

    @Test
    void uneAutreCleRefuseLeJeton() {
        QrTokenCodec other = new QrTokenCodec("une-autre-cle-une-autre-cle-une-autre-cle");
        assertTrue(other.verify(codec.sign(ID)).isEmpty());
    }

    @Test
    void lExtractionAccepteLUrlDuQrOuLeJetonSeul() {
        String token = codec.sign(ID);
        assertEquals(token, QrTokenCodec.extractToken("https://exemple.ml/verify/" + token + "?utm=1#x"));
        assertEquals(token, QrTokenCodec.extractToken("  " + token + " "));
        assertTrue(codec.verify(QrTokenCodec.extractToken("http://localhost:3000/verify/" + token)).isPresent());
    }

    @Test
    void unSecretTropCourtEstRefuse() {
        assertThrows(IllegalArgumentException.class, () -> new QrTokenCodec("trop-court"));
    }
}
