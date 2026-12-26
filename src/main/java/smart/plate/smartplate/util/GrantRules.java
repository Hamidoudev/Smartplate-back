package smart.plate.smartplate.util;

import java.time.Instant;

/** Règles pures des autorisations d'accès à la géolocalisation (testables sans base de données). */
public final class GrantRules {

    public static final int MIN_MINUTES = 15;

    private GrantRules() {}

    /** Une autorisation est active si elle n'est pas révoquée et si l'instant est dans sa fenêtre [début, fin[. */
    public static boolean isActive(Instant validFrom, Instant validUntil, Instant revokedAt, Instant now) {
        return revokedAt == null && !now.isBefore(validFrom) && now.isBefore(validUntil);
    }

    /** Borne une durée demandée entre 15 minutes et la durée maximale autorisée. */
    public static int clampMinutes(int requested, int maxHours) {
        int max = Math.max(MIN_MINUTES, maxHours * 60);
        return Math.min(max, Math.max(MIN_MINUTES, requested));
    }
}
