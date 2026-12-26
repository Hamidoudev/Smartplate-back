-- Propriétaire créé au guichet : il peut ne pas (encore) avoir de compte en ligne
ALTER TABLE owners ALTER COLUMN user_id DROP NOT NULL;

-- Type de demande, canal (en ligne / guichet) et auteur du dossier
ALTER TABLE registrations ADD COLUMN type       VARCHAR(30) NOT NULL DEFAULT 'FIRST_REGISTRATION';
ALTER TABLE registrations ADD COLUMN channel    VARCHAR(20) NOT NULL DEFAULT 'ONLINE';
ALTER TABLE registrations ADD COLUMN created_by UUID REFERENCES users (id);
