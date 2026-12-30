-- Los ODS son opcionales y el autor puede elegir cualquier cantidad del
-- catálogo oficial. Las declaraciones históricas conservan su marcador de
-- principal, pero las nuevas selecciones ya no tienen esa jerarquía.
ALTER TABLE projects
    ALTER COLUMN sdg_declaration_required SET DEFAULT FALSE;

UPDATE projects
SET sdg_declaration_required = FALSE
WHERE sdg_declaration_required;

DROP INDEX uk_project_sdg_contributions_one_primary;
