package smart.plate.smartplate.enums;

/** Événements qui font évoluer un dossier. */
public enum RegistrationEvent {
    SUBMIT,               // propriétaire : soumission ou re-soumission
    START_AI_ANALYSIS,    // système : lancement de l'analyse
    AI_COMPLETE,          // IA : résultat COMPLETE
    AI_INCOMPLETE,        // IA : résultat INCOMPLETE
    AI_REVIEW_REQUIRED,   // IA : résultat REVIEW_REQUIRED
    AI_ERROR_RETRY,       // IA : PROCESSING_ERROR, nouvelle tentative
    AI_ERROR_ESCALATE,    // IA : PROCESSING_ERROR, trop d'échecs, examen humain
    REQUEST_CORRECTION,   // agent : demande de pièces ou de correction
    APPROVE,              // agent : validation finale
    REJECT,               // agent : rejet motivé
    CANCEL                // propriétaire : annulation
}
