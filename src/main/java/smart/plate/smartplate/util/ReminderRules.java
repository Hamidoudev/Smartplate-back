package smart.plate.smartplate.util;

/** Quand prévenir le propriétaire : à 30, 15, 7 et 1 jours de l'échéance, puis une fois quand le document est expiré. */
public final class ReminderRules {

    /** Seuils en jours, du plus petit au plus grand. */
    private static final int[] THRESHOLDS = {1, 7, 15, 30};

    /** Seuil attribué à un document déjà expiré. */
    public static final int EXPIRED = -1;

    /** Un document expiré depuis plus longtemps n'est plus signalé (évite d'inonder les propriétaires au premier lancement). */
    public static final int EXPIRED_WINDOW_DAYS = 30;

    private ReminderRules() {}

    /**
     * Seuil à signaler pour un nombre de jours restants, ou null s'il n'y a rien à signaler (échéance lointaine ou expiré depuis trop longtemps).
     * Un contrôle manqué pendant quelques jours n'est pas grave : on retombe sur le seuil le plus proche, une seule fois.
     */
    public static Integer thresholdFor(long daysLeft) {
        if (daysLeft < 0) {
            return daysLeft >= -EXPIRED_WINDOW_DAYS ? EXPIRED : null;
        }
        for (int t : THRESHOLDS) {
            if (daysLeft <= t) {
                return t;
            }
        }
        return null;
    }
}
