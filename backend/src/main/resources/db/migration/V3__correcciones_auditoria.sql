-- Cierra los huecos detectados al auditar el esquema inicial contra UC-01,
-- RF-002, RN-007 y el contrato del frontend.

-- 1. Nombre del usuario. UC-01 lo captura en el registro y el frontend lo
-- declara obligatorio; el esquema inicial lo omitió.
ALTER TABLE users ADD COLUMN full_name VARCHAR(255);
UPDATE users SET full_name = split_part(email, '@', 1) WHERE full_name IS NULL;
ALTER TABLE users ALTER COLUMN full_name SET NOT NULL;

-- 2. Aprobación de cuenta (RF-002, postcondición de UC-01). Es distinta de
-- `active`: una cuenta puede estar pendiente de aprobación sin haber sido
-- desactivada, y una aprobada puede desactivarse después. El valor por
-- defecto es el restrictivo, para que un alta que olvide fijarlo no pueda
-- iniciar sesión.
ALTER TABLE users ADD COLUMN account_status VARCHAR(20) NOT NULL DEFAULT 'pendiente';
ALTER TABLE users ADD COLUMN approved_by BIGINT;
ALTER TABLE users ADD COLUMN approved_at TIMESTAMPTZ;

ALTER TABLE users ADD CONSTRAINT ck_users_account_status
    CHECK (account_status IN ('pendiente', 'aprobada', 'rechazada'));

-- RN-008: toda cuenta resuelta conserva la fecha de resolución. `approved_by`
-- queda nulo cuando la aprobación es automática (alta de estudiante) y se
-- llena cuando la resuelve un administrador (alta de profesor).
ALTER TABLE users ADD CONSTRAINT ck_users_approval_resuelta
    CHECK (account_status = 'pendiente' OR approved_at IS NOT NULL);

ALTER TABLE users ADD CONSTRAINT ck_users_approval_trazabilidad
    CHECK (approved_by IS NULL OR approved_at IS NOT NULL);

ALTER TABLE users ADD CONSTRAINT fk_users_approved_by
    FOREIGN KEY (approved_by) REFERENCES users (id) ON DELETE RESTRICT;

CREATE INDEX idx_users_approved_by ON users (approved_by);
CREATE INDEX idx_users_account_status ON users (account_status);

-- 3. Los roles son un conjunto cerrado, no un catálogo administrable.
ALTER TABLE roles ADD CONSTRAINT ck_roles_name
    CHECK (name IN ('ADMINISTRADOR', 'ESTUDIANTE', 'PROFESOR'));

-- 4. Borrado lógico de adjuntos (RN-007). El binario en el almacenamiento de
-- objetos se conserva; solo se marca el metadato.
ALTER TABLE attachments ADD COLUMN deleted_at TIMESTAMPTZ;
ALTER TABLE attachments ADD COLUMN deleted_by BIGINT;

ALTER TABLE attachments ADD CONSTRAINT ck_attachments_borrado_trazabilidad
    CHECK ((deleted_by IS NULL) = (deleted_at IS NULL));

ALTER TABLE attachments ADD CONSTRAINT fk_attachments_deleted_by
    FOREIGN KEY (deleted_by) REFERENCES users (id) ON DELETE RESTRICT;

CREATE INDEX idx_attachments_deleted_by ON attachments (deleted_by);
CREATE INDEX idx_attachments_project_vigentes
    ON attachments (project_id) WHERE deleted_at IS NULL;

-- 5. Objetivos específicos y palabras clave son listas. Guardarlas como TEXT
-- plano obligaba a inventar un delimitador y a analizarlo en cada lectura.
ALTER TABLE projects
    ALTER COLUMN specific_objectives TYPE TEXT[]
    USING CASE
        WHEN specific_objectives IS NULL OR btrim(specific_objectives) = '' THEN NULL
        ELSE ARRAY[specific_objectives]
    END;

ALTER TABLE projects
    ALTER COLUMN keywords TYPE TEXT[]
    USING CASE
        WHEN keywords IS NULL OR btrim(keywords) = '' THEN NULL
        ELSE ARRAY[keywords]
    END;
