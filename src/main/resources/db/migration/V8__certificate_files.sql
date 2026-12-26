-- Pièce scannée jointe à un document administratif (attestation d'assurance, certificat de visite technique, quittance de vignette…).
ALTER TABLE vehicle_certificates
    ADD COLUMN file_path         VARCHAR(300),
    ADD COLUMN file_name         VARCHAR(200),
    ADD COLUMN file_content_type VARCHAR(60),
    ADD COLUMN file_size         BIGINT,
    ADD COLUMN file_sha256       VARCHAR(64);
