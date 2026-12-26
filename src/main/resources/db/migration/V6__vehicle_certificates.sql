-- Documents administratifs d'un véhicule : assurance, visite technique, vignette, carte grise, licence de transport, quitus douanier.
-- Plusieurs lignes par type (historique des renouvellements) ; le « document en cours » est calculé à la lecture.
CREATE TABLE vehicle_certificates (
    id              UUID PRIMARY KEY,
    vehicle_id      UUID         NOT NULL REFERENCES vehicles (id),
    type            VARCHAR(40)  NOT NULL,
    number          VARCHAR(80),
    issuer          VARCHAR(160),
    issued_on       DATE,
    valid_from      DATE,
    valid_until     DATE,
    amount_xof      BIGINT,
    notes           VARCHAR(500),
    revoked_at      TIMESTAMPTZ,
    revoked_reason  VARCHAR(300),
    created_by      UUID REFERENCES users (id),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_certificates_vehicle ON vehicle_certificates (vehicle_id, type);
CREATE INDEX idx_certificates_valid_until ON vehicle_certificates (valid_until);
