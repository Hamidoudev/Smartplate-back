package smart.plate.smartplate.enums;

/** Statuts possibles d'un dossier d'immatriculation. */
public enum RegistrationStatus {
    DRAFT,                // brouillon, le propriétaire complète son dossier
    SUBMITTED,            // soumis, en attente d'analyse IA
    AI_PROCESSING,        // analyse OCR / prévalidation en cours
    PENDING_OWNER_ACTION, // pièces manquantes ou correction demandée
    PENDING_ADMIN_REVIEW, // prévalidé (ou à examiner), en attente de l'agent
    APPROVED,             // approuvé : numéro d'immatriculation attribué
    REJECTED,             // rejeté (motif obligatoire)
    CANCELLED;            // annulé par le propriétaire

    public boolean isTerminal() {
        return this == APPROVED || this == REJECTED || this == CANCELLED;
    }
}
