-- Notifications d'échéance des documents d'un véhicule. Une seule notification par document et par seuil (30, 15, 7, 1 jours, expiré) :
-- l'index unique rend le contrôle périodique sans danger s'il est relancé.
CREATE TABLE notifications (
    id               UUID PRIMARY KEY,
    user_id          UUID         NOT NULL REFERENCES users (id),
    vehicle_id       UUID         NOT NULL REFERENCES vehicles (id),
    certificate_id   UUID         NOT NULL REFERENCES vehicle_certificates (id),
    kind             VARCHAR(30)  NOT NULL,
    threshold_days   INTEGER      NOT NULL,
    certificate_type VARCHAR(40)  NOT NULL,
    vehicle_label    VARCHAR(160) NOT NULL,
    valid_until      DATE         NOT NULL,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    read_at          TIMESTAMPTZ,
    email_status     VARCHAR(20)  NOT NULL,
    email_error      VARCHAR(400),
    email_sent_at    TIMESTAMPTZ
);

CREATE UNIQUE INDEX uq_notifications_once ON notifications (certificate_id, threshold_days);
CREATE INDEX idx_notifications_user ON notifications (user_id, created_at DESC);
