-- Docente a cargo en el perfil del estudiante y alcance docente en las vistas
-- territoriales del mapa.
--
-- 1. `profiles.tutor_id` guarda el profesor que el estudiante elige al
--    registrarse, de modo que sus proyectos nuevos queden vinculados de forma
--    automática a ese docente para seguimiento y revisión.
-- 2. `territorial_project_read` añade `tutor_id` al final (manteniendo todas
--    las columnas previas en el mismo orden) y `territorial_account_read`
--    expone `professor` para que el mapa territorial muestre a cada profesor
--    los proyectos de sus estudiantes sin cruzar la frontera del módulo.

ALTER TABLE profiles
    ADD COLUMN tutor_id BIGINT;

ALTER TABLE profiles
    ADD CONSTRAINT fk_profiles_tutor
        FOREIGN KEY (tutor_id) REFERENCES users (id) ON DELETE RESTRICT;

CREATE INDEX idx_profiles_tutor_id ON profiles (tutor_id);

COMMENT ON COLUMN profiles.tutor_id IS
    'Profesor a cargo elegido por el estudiante al registrarse; se hereda en sus proyectos nuevos.';

CREATE OR REPLACE VIEW territorial_project_read AS
SELECT proyecto.id,
       proyecto.code,
       proyecto.title,
       proyecto.status,
       proyecto.owner_id,
       proyecto.category_id,
       categoria.name AS category_name,
       categoria.slug AS category_slug,
       proyecto.project_type_id,
       tipo.name AS project_type_name,
       proyecto.municipality_id,
       municipio.name AS municipality_name,
       municipio.dane_code AS municipality_dane_code,
       municipio.latitude,
       municipio.longitude,
       departamento.id AS department_id,
       departamento.name AS department_name,
       departamento.dane_code AS department_dane_code,
       proyecto.group_id,
       grupo.name AS group_name,
       universidad.id AS university_id,
       universidad.name AS university_name,
       proyecto.year,
       proyecto.created_at,
       proyecto.summary,
       proyecto.general_objective,
       proyecto.specific_objectives,
       proyecto.impact,
       principal.author_name AS principal_author_name,
       recepcion.received_at,
       publicacion.published_at,
       (
           proyecto.status = 'publicado'
           AND COALESCE(consentimiento.accepted, FALSE)
       ) AS publication_visible,
       proyecto.tutor_id
FROM projects proyecto
LEFT JOIN categories categoria ON categoria.id = proyecto.category_id
LEFT JOIN project_types tipo ON tipo.id = proyecto.project_type_id
LEFT JOIN municipalities municipio ON municipio.id = proyecto.municipality_id
LEFT JOIN departments departamento ON departamento.id = municipio.department_id
LEFT JOIN academic_groups grupo ON grupo.id = proyecto.group_id
LEFT JOIN subjects asignatura ON asignatura.id = grupo.subject_id
LEFT JOIN faculties facultad ON facultad.id = asignatura.faculty_id
LEFT JOIN universities universidad ON universidad.id = facultad.university_id
LEFT JOIN project_authors principal
       ON principal.project_id = proyecto.id AND principal.is_principal
LEFT JOIN publication_consents consentimiento
       ON consentimiento.project_id = proyecto.id
LEFT JOIN LATERAL (
    SELECT MIN(historial.created_at) AS received_at
    FROM project_status_history historial
    WHERE historial.project_id = proyecto.id
      AND historial.new_status = 'enviado'
) recepcion ON TRUE
LEFT JOIN LATERAL (
    SELECT MAX(historial.created_at) AS published_at
    FROM project_status_history historial
    WHERE historial.project_id = proyecto.id
      AND historial.new_status = 'publicado'
) publicacion ON TRUE;

CREATE OR REPLACE VIEW territorial_account_read AS
SELECT cuenta.id AS user_id,
       (
           cuenta.active
           AND cuenta.account_status = 'aprobada'
           AND cuenta.suspension <> 'total'
       ) AS can_authenticate,
       EXISTS (
           SELECT 1
           FROM user_roles asignacion
           JOIN roles rol ON rol.id = asignacion.role_id
           WHERE asignacion.user_id = cuenta.id
             AND rol.name = 'ADMINISTRADOR'
       ) AS administrator,
       EXISTS (
           SELECT 1
           FROM user_roles asignacion
           JOIN roles rol ON rol.id = asignacion.role_id
           WHERE asignacion.user_id = cuenta.id
             AND rol.name = 'PROFESOR'
       ) AS professor
FROM users cuenta;
