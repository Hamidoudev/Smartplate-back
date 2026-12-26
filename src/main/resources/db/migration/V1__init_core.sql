-- PostGIS est utilisé quand il est installé (image Docker postgis/postgis). Sans lui, tout fonctionne :
-- les recherches par rayon passent alors par la formule de Haversine (voir VehiclePositionRepository).
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_available_extensions WHERE name = 'postgis') THEN
        CREATE EXTENSION IF NOT EXISTS postgis;
    ELSE
        RAISE NOTICE 'PostGIS non disponible : fonctionnement sans extension spatiale';
    END IF;
END
$$;

-- Rôles ---------------------------------------------------------------
CREATE TABLE roles (
    id   BIGSERIAL PRIMARY KEY,
    name VARCHAR(50) NOT NULL UNIQUE
);

INSERT INTO roles (name) VALUES ('OWNER'), ('ADMIN_AGENT'), ('CONTROL_AGENT'), ('ADMIN');

-- Utilisateurs --------------------------------------------------------
CREATE TABLE users (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email         VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    full_name     VARCHAR(255) NOT NULL,
    enabled       BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE user_roles (
    user_id UUID   NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    role_id BIGINT NOT NULL REFERENCES roles (id),
    PRIMARY KEY (user_id, role_id)
);

-- Propriétaires -------------------------------------------------------
CREATE TABLE owners (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    UUID         NOT NULL UNIQUE REFERENCES users (id),
    first_name VARCHAR(100) NOT NULL,
    last_name  VARCHAR(100) NOT NULL,
    phone      VARCHAR(50),
    address    VARCHAR(255),
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- Véhicules -----------------------------------------------------------
CREATE TABLE vehicles (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_id          UUID         NOT NULL REFERENCES owners (id),
    brand             VARCHAR(100) NOT NULL,
    model             VARCHAR(100) NOT NULL,
    category          VARCHAR(50),
    color             VARCHAR(50),
    manufacture_year  INTEGER,
    vin               VARCHAR(32)  NOT NULL UNIQUE,
    status            VARCHAR(30)  NOT NULL,
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_vehicles_owner ON vehicles (owner_id);

-- Dossiers d'immatriculation -----------------------------------------
CREATE SEQUENCE registration_number_seq START 1;

CREATE TABLE registrations (
    id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id            UUID        NOT NULL REFERENCES vehicles (id),
    status                VARCHAR(30) NOT NULL,
    prevalidation_result  VARCHAR(30),
    registration_number   VARCHAR(50) UNIQUE,
    decision_reason       TEXT,
    decided_by            UUID REFERENCES users (id),
    submitted_at          TIMESTAMPTZ,
    decided_at            TIMESTAMPTZ,
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    version               BIGINT      NOT NULL DEFAULT 0
);

CREATE INDEX idx_registrations_status ON registrations (status);
CREATE INDEX idx_registrations_vehicle ON registrations (vehicle_id);

-- Journal d'audit -----------------------------------------------------
CREATE TABLE audit_logs (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    actor_id    UUID,
    action      VARCHAR(100) NOT NULL,
    entity_type VARCHAR(50),
    entity_id   VARCHAR(64),
    outcome     VARCHAR(20)  NOT NULL,
    details     TEXT,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_audit_logs_created ON audit_logs (created_at);
