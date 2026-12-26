-- Plaques : une par émission ; l'historique d'un véhicule garde les plaques remplacées
CREATE TABLE plates (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id         UUID         NOT NULL REFERENCES vehicles (id),
    registration_id    UUID REFERENCES registrations (id),
    plate_number       VARCHAR(50)  NOT NULL,
    status             VARCHAR(20)  NOT NULL,
    token_id           VARCHAR(32)  NOT NULL UNIQUE,   -- identifiant opaque signé dans le QR code
    nfc_reference      VARCHAR(32)  NOT NULL UNIQUE,   -- référence NFC (simulée)
    issued_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    status_reason      TEXT,
    status_changed_at  TIMESTAMPTZ,
    status_changed_by  UUID REFERENCES users (id)
);

CREATE INDEX idx_plates_vehicle ON plates (vehicle_id);
CREATE INDEX idx_plates_number ON plates (plate_number);
-- Un véhicule n'a qu'une seule plaque active à la fois
CREATE UNIQUE INDEX uq_plates_active_vehicle ON plates (vehicle_id) WHERE status = 'ACTIVE';

-- Anomalies signalées par les agents de contrôle
CREATE TABLE anomaly_reports (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    plate_id       UUID REFERENCES plates (id),
    plate_number   VARCHAR(50),
    vehicle_label  VARCHAR(255),
    reported_by    UUID         NOT NULL REFERENCES users (id),
    type           VARCHAR(30)  NOT NULL,
    note           TEXT,
    status         VARCHAR(10)  NOT NULL DEFAULT 'OPEN',
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    closed_at      TIMESTAMPTZ,
    closed_by      UUID REFERENCES users (id)
);

CREATE INDEX idx_anomaly_status ON anomaly_reports (status, created_at DESC);
