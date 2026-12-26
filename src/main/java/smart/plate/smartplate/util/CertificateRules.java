package smart.plate.smartplate.util;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import smart.plate.smartplate.enums.CertificateStatus;
import smart.plate.smartplate.enums.CertificateType;
import smart.plate.smartplate.enums.ComplianceLevel;

/** Règles de validité des documents d'un véhicule. Pures (aucune base de données) donc testables seules. */
public final class CertificateRules {

    /** Nombre de jours avant l'échéance à partir duquel un document est « bientôt expiré ». */
    public static final int SOON_DAYS = 30;

    /** Documents exigés pour tout véhicule : leur absence rend le véhicule non conforme. */
    public static final Set<CertificateType> REQUIRED = EnumSet.of(CertificateType.REGISTRATION_CERTIFICATE,
            CertificateType.INSURANCE, CertificateType.TECHNICAL_INSPECTION, CertificateType.ANNUAL_TAX);

    private static final Set<CertificateType> EXPIRY_REQUIRED = EnumSet.of(CertificateType.INSURANCE,
            CertificateType.TECHNICAL_INSPECTION, CertificateType.ANNUAL_TAX, CertificateType.TRANSPORT_LICENSE);

    private CertificateRules() {}

    public static boolean requiresExpiry(CertificateType type) {
        return EXPIRY_REQUIRED.contains(type);
    }

    public static CertificateStatus statusOf(LocalDate validFrom, LocalDate validUntil, boolean revoked, LocalDate today) {
        if (revoked) {
            return CertificateStatus.REVOKED;
        }
        if (validFrom != null && today.isBefore(validFrom)) {
            return CertificateStatus.NOT_YET_VALID;
        }
        if (validUntil == null) {
            return CertificateStatus.VALID;
        }
        if (today.isAfter(validUntil)) {
            return CertificateStatus.EXPIRED;
        }
        return ChronoUnit.DAYS.between(today, validUntil) <= SOON_DAYS ? CertificateStatus.EXPIRING_SOON : CertificateStatus.VALID;
    }

    /** Jours restants (négatif si expiré) ; null pour un document sans échéance. */
    public static Long daysLeft(LocalDate validUntil, LocalDate today) {
        return validUntil == null ? null : ChronoUnit.DAYS.between(today, validUntil);
    }

    public static boolean isCompliant(CertificateStatus status) {
        return status == CertificateStatus.VALID || status == CertificateStatus.EXPIRING_SOON;
    }

    /** Situation globale à partir du statut du document en cours de chaque type (types absents : seuls les exigés comptent comme manquants). */
    public static ComplianceLevel level(Map<CertificateType, CertificateStatus> current) {
        boolean attention = false;
        for (CertificateType type : REQUIRED) {
            CertificateStatus s = current.getOrDefault(type, CertificateStatus.MISSING);
            if (!isCompliant(s)) {
                return ComplianceLevel.NON_COMPLIANT;
            }
            attention |= s == CertificateStatus.EXPIRING_SOON;
        }
        for (Map.Entry<CertificateType, CertificateStatus> e : current.entrySet()) {
            if (REQUIRED.contains(e.getKey())) {
                continue;
            }
            // un document facultatif qu'on a enregistré doit lui aussi être en règle
            if (e.getValue() == CertificateStatus.EXPIRED || e.getValue() == CertificateStatus.REVOKED) {
                return ComplianceLevel.NON_COMPLIANT;
            }
            attention |= e.getValue() == CertificateStatus.EXPIRING_SOON;
        }
        return attention ? ComplianceLevel.ATTENTION : ComplianceLevel.COMPLIANT;
    }

    /** Document en cours parmi plusieurs du même type : d'abord un document en règle, puis la plus lointaine échéance, puis le plus récent. */
    public static <T> Optional<T> pickCurrent(Collection<T> items, Function<T, CertificateStatus> status,
                                              Function<T, LocalDate> validUntil, Function<T, Instant> createdAt) {
        Comparator<T> byCompliance = Comparator.comparing(x -> isCompliant(status.apply(x)));
        Comparator<T> byEnd = Comparator.comparing(x -> {
            LocalDate end = validUntil.apply(x);
            return end == null ? LocalDate.MAX : end;
        });
        Comparator<T> byCreation = Comparator.comparing(createdAt);
        return items.stream().max(byCompliance.thenComparing(byEnd).thenComparing(byCreation));
    }
}
