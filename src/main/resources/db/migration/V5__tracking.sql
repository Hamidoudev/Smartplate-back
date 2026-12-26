-- Dispositifs de géolocalisation (simulés pour le prototype) : un par véhicule
CREATE TABLE tracking_devices (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id         UUID         NOT NULL UNIQUE REFERENCES vehicles (id),
    device_identifier  VARCHAR(50)  NOT NULL UNIQUE,
    simulated          BOOLEAN      NOT NULL DEFAULT TRUE,
    active             BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- Positions GPS.
CREATE TABLE vehicle_positions (
    id           BIGSERIAL PRIMARY KEY,
    vehicle_id   UUID             NOT NULL REFERENCES vehicles (id),
    recorded_at  TIMESTAMPTZ      NOT NULL,
    latitude     DOUBLE PRECISION NOT NULL,
    longitude    DOUBLE PRECISION NOT NULL,
    speed_kmh    DOUBLE PRECISION,
    heading      DOUBLE PRECISION,
    source       VARCHAR(20)      NOT NULL
);

CREATE INDEX idx_positions_vehicle_time ON vehicle_positions (vehicle_id, recorded_at DESC);
CREATE INDEX idx_positions_time ON vehicle_positions (recorded_at);

-- Avec PostGIS : la colonne "geom" est CALCULÉE par la base à partir de latitude/longitude et indexée (GiST) ;
-- elle sert aux requêtes spatiales (rayon, zone). Sans PostGIS, on s'en passe.
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_extension WHERE extname = 'postgis') THEN
        ALTER TABLE vehicle_positions ADD COLUMN geom geometry(Point, 4326)
            GENERATED ALWAYS AS (ST_SetSRID(ST_MakePoint(longitude, latitude), 4326)) STORED;
        CREATE INDEX idx_positions_geom ON vehicle_positions USING GIST (geom);
    END IF;
END
$$;

-- Demandes d'accès aux positions d'un véhicule (motif et durée obligatoires)
CREATE TABLE access_requests (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    requester_id       UUID         NOT NULL REFERENCES users (id),
    vehicle_id         UUID         NOT NULL REFERENCES vehicles (id),
    purpose            TEXT         NOT NULL,
    requested_minutes  INTEGER      NOT NULL,
    status             VARCHAR(20)  NOT NULL,
    decided_by         UUID REFERENCES users (id),
    decided_at         TIMESTAMPTZ,
    decision_note      TEXT,
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_access_requests_status ON access_requests (status, created_at);
CREATE INDEX idx_access_requests_requester ON access_requests (requester_id, created_at DESC);

-- Autorisations accordées (limitées dans le temps, révocables)
CREATE TABLE access_grants (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    request_id     UUID         NOT NULL UNIQUE REFERENCES access_requests (id),
    vehicle_id     UUID         NOT NULL REFERENCES vehicles (id),
    grantee_id     UUID         NOT NULL REFERENCES users (id),
    valid_from     TIMESTAMPTZ  NOT NULL,
    valid_until    TIMESTAMPTZ  NOT NULL,
    revoked_at     TIMESTAMPTZ,
    revoked_by     UUID REFERENCES users (id),
    revoke_reason  TEXT,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_access_grants_lookup ON access_grants (grantee_id, vehicle_id, valid_until);

-- Journal de chaque consultation de positions
CREATE TABLE access_logs (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    grant_id    UUID REFERENCES access_grants (id),
    user_id     UUID         NOT NULL REFERENCES users (id),
    vehicle_id  UUID         NOT NULL REFERENCES vehicles (id),
    action      VARCHAR(30)  NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_access_logs_vehicle ON access_logs (vehicle_id, created_at DESC);
