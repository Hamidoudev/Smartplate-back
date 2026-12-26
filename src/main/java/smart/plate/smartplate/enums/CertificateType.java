package smart.plate.smartplate.enums;

/** Documents administratifs liés à un véhicule. Liste de travail, à confirmer avec les procédures maliennes. */
public enum CertificateType {
    REGISTRATION_CERTIFICATE,   // carte grise / certificat d'immatriculation (émis à l'approbation du dossier)
    INSURANCE,                  // assurance (attestation, carte brune CEDEAO)
    TECHNICAL_INSPECTION,       // visite technique
    ANNUAL_TAX,                 // vignette (taxe annuelle)
    TRANSPORT_LICENSE,          // licence / carte de transport (véhicules professionnels)
    CUSTOMS_CLEARANCE           // quitus / dédouanement (véhicules importés)
}
