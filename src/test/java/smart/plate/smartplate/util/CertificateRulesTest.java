package smart.plate.smartplate.util;

import static org.junit.jupiter.api.Assertions.*;
import static smart.plate.smartplate.enums.CertificateStatus.*;
import static smart.plate.smartplate.enums.CertificateType.*;

import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import smart.plate.smartplate.enums.CertificateStatus;
import smart.plate.smartplate.enums.CertificateType;
import smart.plate.smartplate.enums.ComplianceLevel;

class CertificateRulesTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 20);

    @Test
    void statutsSelonLesDates() {
        assertEquals(VALID, CertificateRules.statusOf(null, null, false, TODAY));
        assertEquals(VALID, CertificateRules.statusOf(TODAY.minusDays(5), TODAY.plusDays(31), false, TODAY));
        assertEquals(EXPIRING_SOON, CertificateRules.statusOf(null, TODAY.plusDays(30), false, TODAY));
        assertEquals(EXPIRING_SOON, CertificateRules.statusOf(null, TODAY, false, TODAY));       // dernier jour : encore valable
        assertEquals(EXPIRED, CertificateRules.statusOf(null, TODAY.minusDays(1), false, TODAY));
        assertEquals(NOT_YET_VALID, CertificateRules.statusOf(TODAY.plusDays(1), TODAY.plusDays(300), false, TODAY));
        assertEquals(REVOKED, CertificateRules.statusOf(null, TODAY.plusDays(300), true, TODAY)); // la révocation l'emporte
    }

    @Test
    void joursRestants() {
        assertEquals(10L, CertificateRules.daysLeft(TODAY.plusDays(10), TODAY));
        assertEquals(-3L, CertificateRules.daysLeft(TODAY.minusDays(3), TODAY));
        assertNull(CertificateRules.daysLeft(null, TODAY));
    }

    @Test
    void situationGlobale() {
        Map<CertificateType, CertificateStatus> ok = new EnumMap<>(CertificateType.class);
        ok.put(REGISTRATION_CERTIFICATE, VALID);
        ok.put(INSURANCE, VALID);
        ok.put(TECHNICAL_INSPECTION, VALID);
        ok.put(ANNUAL_TAX, VALID);
        assertEquals(ComplianceLevel.COMPLIANT, CertificateRules.level(ok));

        Map<CertificateType, CertificateStatus> soon = new EnumMap<>(ok);
        soon.put(INSURANCE, EXPIRING_SOON);
        assertEquals(ComplianceLevel.ATTENTION, CertificateRules.level(soon));

        Map<CertificateType, CertificateStatus> missing = new EnumMap<>(ok);
        missing.remove(ANNUAL_TAX);                       // vignette jamais enregistrée
        assertEquals(ComplianceLevel.NON_COMPLIANT, CertificateRules.level(missing));

        Map<CertificateType, CertificateStatus> expired = new EnumMap<>(ok);
        expired.put(TECHNICAL_INSPECTION, EXPIRED);
        assertEquals(ComplianceLevel.NON_COMPLIANT, CertificateRules.level(expired));

        Map<CertificateType, CertificateStatus> transport = new EnumMap<>(ok);
        transport.put(TRANSPORT_LICENSE, EXPIRED);        // facultatif, mais enregistré donc exigé
        assertEquals(ComplianceLevel.NON_COMPLIANT, CertificateRules.level(transport));

        assertEquals(ComplianceLevel.NON_COMPLIANT, CertificateRules.level(Map.of()));
    }

    private record Cert(CertificateStatus status, LocalDate end, Instant created) {}

    @Test
    void documentEnCours() {
        Instant t0 = Instant.parse("2026-01-01T00:00:00Z");
        Cert old = new Cert(EXPIRED, TODAY.minusDays(200), t0);
        Cert current = new Cert(VALID, TODAY.plusDays(100), t0.plusSeconds(10));
        Cert future = new Cert(NOT_YET_VALID, TODAY.plusDays(500), t0.plusSeconds(20));
        Cert picked = CertificateRules.pickCurrent(List.of(old, current, future), Cert::status, Cert::end, Cert::created).orElseThrow();
        assertSame(current, picked);                      // un document en règle l'emporte sur un document futur

        Cert onlyOld = new Cert(EXPIRED, TODAY.minusDays(5), t0);
        Cert older = new Cert(EXPIRED, TODAY.minusDays(90), t0);
        assertSame(onlyOld, CertificateRules.pickCurrent(List.of(older, onlyOld), Cert::status, Cert::end, Cert::created).orElseThrow());
        assertTrue(CertificateRules.pickCurrent(List.<Cert>of(), Cert::status, Cert::end, Cert::created).isEmpty());
    }

    @Test
    void echeanceObligatoireSeulementPourLesDocumentsPeriodiques() {
        assertTrue(CertificateRules.requiresExpiry(INSURANCE));
        assertTrue(CertificateRules.requiresExpiry(ANNUAL_TAX));
        assertFalse(CertificateRules.requiresExpiry(REGISTRATION_CERTIFICATE));
        assertFalse(CertificateRules.requiresExpiry(CUSTOMS_CLEARANCE));
    }
}
