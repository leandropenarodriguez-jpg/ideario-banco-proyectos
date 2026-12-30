-- Bloque 9.A: bandejas privadas del autor.
--
-- La propiedad no es un filtro opcional: todas las lecturas de estas bandejas
-- empiezan por `owner_id`, recortan por un conjunto cerrado de estados y
-- ordenan por la carga más reciente. Los índices separados de dueño y estado
-- obligan a PostgreSQL a combinar resultados y ordenar después; este índice
-- sigue exactamente la forma de la consulta y sirve también al conteo de cupo
-- de borradores sin recorrer los proyectos de otras cuentas.
CREATE INDEX idx_projects_owner_status_created
    ON projects (owner_id, status, created_at DESC, id DESC);
