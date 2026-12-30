-- Decisión del 28-jul: el administrador de nivel superior sí crea proyectos y
-- sí puede decidir sobre los suyos, pero nunca en silencio.
--
-- Cuando la separación de funciones no es viable —el equipo son tres personas—
-- el control que prescribe ISO 27001 A.5.3 no es prohibir sino registrar. El
-- riesgo no es la autorrevisión: es la autorrevisión que no se nota. Estas dos
-- columnas son ese registro.
--
-- Van en las dos tablas por la misma razón que `automated` en V12: el historial
-- se lee de `project_status_history` y la decisión se guarda en
-- `project_reviews`. Una marca en una sola de las dos obligaría a cruzarlas para
-- saber lo que ocurrió, y lo que hay que cruzar acaba no mirándose.

ALTER TABLE project_reviews
    ADD COLUMN self_reviewed BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE project_status_history
    ADD COLUMN self_reviewed BOOLEAN NOT NULL DEFAULT FALSE;

-- La vista de auditoría lista autorrevisiones de todos los proyectos ordenadas
-- por fecha. Sin este índice sería un recorrido completo de la tabla para
-- devolver las pocas filas que llevan la marca.
CREATE INDEX idx_project_reviews_self_reviewed
    ON project_reviews (reviewed_at DESC)
    WHERE self_reviewed;

COMMENT ON COLUMN project_reviews.self_reviewed IS
    'La decisión la tomó el propio autor del proyecto. Solo el administrador de '
    'nivel superior puede hacerlo; a cualquier otro se le responde 403.';

-- No hay restricción que ate esta marca a `users.superadmin`: exigiría una
-- subconsulta, que PostgreSQL no admite en un CHECK. La regla vive en el
-- dominio, que es donde se puede explicar el motivo del rechazo.
