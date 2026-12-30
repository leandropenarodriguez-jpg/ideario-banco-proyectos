-- V24 abrió la escritura multi-localización. Esta vista es la frontera de
-- lectura para mapa e indicadores y conserva compatibilidad con proyectos que
-- todavía solo tienen el municipio principal de `projects`.
CREATE UNIQUE INDEX IF NOT EXISTS uk_project_locations_project_municipality
    ON project_locations (project_id, municipality_id);

CREATE OR REPLACE VIEW territorial_project_location_read AS
SELECT ubicacion.id,
       ubicacion.project_id,
       ubicacion.municipality_id,
       municipio.name AS municipality_name,
       municipio.dane_code AS municipality_dane_code,
       municipio.latitude,
       municipio.longitude,
       departamento.id AS department_id,
       departamento.name AS department_name,
       departamento.dane_code AS department_dane_code,
       ubicacion.populated_center,
       ubicacion.reservation,
       ubicacion.is_affected_population,
       ubicacion.is_target_population
FROM project_locations ubicacion
JOIN municipalities municipio ON municipio.id = ubicacion.municipality_id
JOIN departments departamento ON departamento.id = municipio.department_id

UNION ALL

SELECT NULL::bigint AS id,
       proyecto.id AS project_id,
       proyecto.municipality_id,
       municipio.name AS municipality_name,
       municipio.dane_code AS municipality_dane_code,
       municipio.latitude,
       municipio.longitude,
       departamento.id AS department_id,
       departamento.name AS department_name,
       departamento.dane_code AS department_dane_code,
       NULL::varchar AS populated_center,
       NULL::varchar AS reservation,
       FALSE AS is_affected_population,
       FALSE AS is_target_population
FROM projects proyecto
JOIN municipalities municipio ON municipio.id = proyecto.municipality_id
JOIN departments departamento ON departamento.id = municipio.department_id
WHERE NOT EXISTS (
    SELECT 1
    FROM project_locations ubicacion
    WHERE ubicacion.project_id = proyecto.id
);
