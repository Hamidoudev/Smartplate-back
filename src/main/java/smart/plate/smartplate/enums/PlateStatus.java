package smart.plate.smartplate.enums;

public enum PlateStatus {
    ACTIVE,     // plaque en service
    REVOKED,    // révoquée par l'administration (fraude, suspension)
    LOST,       // déclarée perdue par le propriétaire : invalide jusqu'au remplacement
    REPLACED    // remplacée par une nouvelle plaque (historique)
}
