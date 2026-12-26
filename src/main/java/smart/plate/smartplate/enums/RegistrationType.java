package smart.plate.smartplate.enums;

/** Type de démarche. Seule la première immatriculation a sa logique métier complète pour l'instant. */
public enum RegistrationType {
    FIRST_REGISTRATION,   // véhicule neuf ou importé
    OWNERSHIP_TRANSFER,   // mutation : changement de propriétaire
    RE_REGISTRATION,      // réimmatriculation / régularisation
    DUPLICATE,            // duplicata de carte grise
    RENEWAL               // renouvellement
}
