-- El punto exacto de cada ubicación de un proyecto.
--
-- Hasta ahora la única coordenada del sistema era el centroide del municipio,
-- así que todos los proyectos de una misma cabecera caían en el mismo punto y
-- el mapa no podía separarlos sin inventar posiciones. Esto da a cada ubicación
-- un punto propio cuando alguien lo declara.
--
-- Nullable a propósito: las ubicaciones ya registradas no lo tienen y **no se
-- les inventa uno**. Sin punto, la lectura territorial cae al centroide del
-- municipio, que es el dato oficial que sí consta.
--
-- Mismo tipo que `municipalities` —NUMERIC(9,6), unos once centímetros— para
-- que la vista pueda elegir entre los dos sin conversión y para no prometer una
-- precisión que ningún origen de este sistema tiene.
ALTER TABLE project_locations
    ADD COLUMN latitude NUMERIC(9, 6),
    ADD COLUMN longitude NUMERIC(9, 6);

-- O van los dos o no va ninguno. Media coordenada no sitúa nada, y dejarla
-- pasar obligaría a cada lectura a decidir qué hacer con el hueco.
ALTER TABLE project_locations
    ADD CONSTRAINT ck_project_locations_par_completo
        CHECK ((latitude IS NULL) = (longitude IS NULL));

ALTER TABLE project_locations
    ADD CONSTRAINT ck_project_locations_latitude
        CHECK (latitude IS NULL OR latitude BETWEEN -90 AND 90);

ALTER TABLE project_locations
    ADD CONSTRAINT ck_project_locations_longitude
        CHECK (longitude IS NULL OR longitude BETWEEN -180 AND 180);

-- La frontera de lectura prefiere el punto declarado y cae al del municipio.
--
-- El `COALESCE` va aquí y no en cada consulta a propósito: mapa, calor,
-- indicadores y agregación hexagonal leen todos por esta vista, y repetir la
-- preferencia en cuatro sitios acabaría con uno de ellos usando el centroide
-- mientras los demás usan el punto —y el conteo del panel dejaría de cuadrar
-- con las gotas del mapa sin que nadie supiera por qué—.
CREATE OR REPLACE VIEW territorial_project_location_read AS
SELECT ubicacion.id,
       ubicacion.project_id,
       ubicacion.municipality_id,
       municipio.name AS municipality_name,
       municipio.dane_code AS municipality_dane_code,
       COALESCE(ubicacion.latitude, municipio.latitude) AS latitude,
       COALESCE(ubicacion.longitude, municipio.longitude) AS longitude,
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
