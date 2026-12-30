-- Bloque 1.F: reversión de una decisión ya tomada por un administrador.
--
-- Una reversión NO puede parecer una decisión normal en la auditoría. Sin estas
-- dos columnas, `aprobado → en_revision` sería indistinguible de cualquier otro
-- movimiento y se perdería tanto el hecho de que alguien deshizo algo como de
-- quién era la decisión deshecha.
ALTER TABLE project_status_history ADD COLUMN reverted_decision_by BIGINT;
ALTER TABLE project_status_history ADD COLUMN reversion_reason TEXT;

ALTER TABLE project_status_history ADD CONSTRAINT fk_psh_reverted_decision_by
    FOREIGN KEY (reverted_decision_by) REFERENCES users (id) ON DELETE RESTRICT;

-- Las dos van juntas o ninguna: una reversión sin motivo escrito no cumple lo
-- que se le exige, y un motivo sin decisión revertida no es una reversión.
ALTER TABLE project_status_history ADD CONSTRAINT ck_psh_reversion_completa
    CHECK ((reverted_decision_by IS NULL) = (reversion_reason IS NULL));

CREATE INDEX idx_psh_reverted_decision_by ON project_status_history (reverted_decision_by);

-- Una fila con `reverted_decision_by` no nulo ES una reversión. No hace falta
-- una bandera aparte, que podría contradecir a la columna.
