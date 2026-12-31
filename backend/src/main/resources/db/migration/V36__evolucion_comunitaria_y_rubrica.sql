-- Evolucion comunitaria de proyectos y rubrica docente estructurada.
-- Todas las columnas son opcionales para conservar compatibilidad total con
-- proyectos y revisiones existentes sin exigir migracion destructiva.

ALTER TABLE projects
    ADD COLUMN community_name VARCHAR(200),
    ADD COLUMN community_ally VARCHAR(200),
    ADD COLUMN beneficiaries_count INTEGER
        CONSTRAINT chk_projects_beneficiaries_count
            CHECK (beneficiaries_count IS NULL OR beneficiaries_count >= 0),
    ADD COLUMN academic_period VARCHAR(20),
    ADD COLUMN coauthors TEXT;

ALTER TABLE project_reviews
    ADD COLUMN rubric_pertinence SMALLINT
        CONSTRAINT chk_reviews_rubric_pertinence
            CHECK (rubric_pertinence IS NULL OR rubric_pertinence BETWEEN 1 AND 5),
    ADD COLUMN rubric_methodology SMALLINT
        CONSTRAINT chk_reviews_rubric_methodology
            CHECK (rubric_methodology IS NULL OR rubric_methodology BETWEEN 1 AND 5),
    ADD COLUMN rubric_evidence SMALLINT
        CONSTRAINT chk_reviews_rubric_evidence
            CHECK (rubric_evidence IS NULL OR rubric_evidence BETWEEN 1 AND 5),
    ADD COLUMN rubric_documentation SMALLINT
        CONSTRAINT chk_reviews_rubric_documentation
            CHECK (rubric_documentation IS NULL OR rubric_documentation BETWEEN 1 AND 5);
