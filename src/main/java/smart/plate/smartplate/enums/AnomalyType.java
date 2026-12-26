package smart.plate.smartplate.enums;

public enum AnomalyType {
    PLATE_MISMATCH,       // la plaque ne correspond pas au véhicule
    TAMPERED_PLATE,       // plaque falsifiée ou endommagée
    INVALID_DOCUMENT,     // document douteux
    SUSPICIOUS_VEHICLE,   // véhicule suspect
    OTHER
}
