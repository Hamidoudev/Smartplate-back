-- Pièces justificatives déposées sur un dossier
CREATE TABLE documents (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    registration_id   UUID         NOT NULL REFERENCES registrations (id) ON DELETE CASCADE,
    type              VARCHAR(30)  NOT NULL,
    original_filename VARCHAR(255) NOT NULL,
    content_type      VARCHAR(100) NOT NULL,
    size_bytes        BIGINT       NOT NULL,
    sha256            VARCHAR(64)  NOT NULL,
    storage_path      VARCHAR(500) NOT NULL,
    uploaded_by       UUID REFERENCES users (id),
    uploaded_at       TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_documents_registration ON documents (registration_id);

-- Résultats d'analyse du service IA (une ligne par analyse ; le détail complet est conservé en JSON texte)
CREATE TABLE ai_analyses (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    registration_id UUID        NOT NULL REFERENCES registrations (id) ON DELETE CASCADE,
    result          VARCHAR(30) NOT NULL,
    engine_version  VARCHAR(50),
    processing_ms   BIGINT,
    details         TEXT        NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_ai_analyses_registration ON ai_analyses (registration_id, created_at DESC);
