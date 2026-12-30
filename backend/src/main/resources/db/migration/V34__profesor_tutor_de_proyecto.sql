-- Vinculación directa de un proyecto con su profesor tutor/revisor.
--
-- Nullable para conservar compatibilidad con proyectos sembrados, proyectos
-- creados por el propio profesor o por un administrador de nivel superior, y
-- borradores aún sin tutor elegido. Cuando se asigna, el servicio valida que
-- corresponda a una cuenta vigente con rol PROFESOR distinta del autor.

ALTER TABLE projects
    ADD COLUMN tutor_id BIGINT;

ALTER TABLE projects
    ADD CONSTRAINT fk_projects_tutor
        FOREIGN KEY (tutor_id) REFERENCES users (id) ON DELETE RESTRICT;

CREATE INDEX idx_projects_tutor_id ON projects (tutor_id);
