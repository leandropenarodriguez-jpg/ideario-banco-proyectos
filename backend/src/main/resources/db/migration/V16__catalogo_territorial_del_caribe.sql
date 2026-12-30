-- Catálogo territorial del Caribe colombiano para el mapa (bloque 3).
-- Fuente oficial: DANE/DIVIPOLA, catálogo actualizado al 30-dic-2024.
-- Descarga: https://www.datos.gov.co/api/views/gdxc-w37w/rows.csv?accessType=DOWNLOAD
-- Recurso: https://www.datos.gov.co/National-Maps/DIVIPOLA-C-digos-municipios/gdxc-w37w
--
-- Se conservan los códigos DANE como clave estable. El upsert actualiza las
-- cuatro capitales de V2 con la coordenada vigente sin cambiar sus IDs, que
-- ya pueden estar referenciados por proyectos o perfiles.

INSERT INTO departments (name, dane_code)
VALUES
    ('Atlántico', '08'),
    ('Bolívar', '13'),
    ('Cesar', '20'),
    ('Córdoba', '23'),
    ('La Guajira', '44'),
    ('Magdalena', '47'),
    ('Sucre', '70'),
    ('Archipiélago de San Andrés, Providencia y Santa Catalina', '88')
ON CONFLICT (dane_code) DO UPDATE
SET name = EXCLUDED.name, updated_at = CURRENT_TIMESTAMP;

-- 197 municipios: Atlántico 23, Bolívar 46, Cesar 25, Córdoba 30,
-- La Guajira 15, Magdalena 30, Sucre 26 y San Andrés 2.
WITH municipality_seed (department_dane_code, dane_code, name, latitude, longitude) AS (
    VALUES
        ('08', '08001', 'Barranquilla', 10.977961, -74.815546),
        ('08', '08078', 'Baranoa', 10.79445, -74.916077),
        ('08', '08137', 'Campo de la Cruz', 10.378291, -74.880847),
        ('08', '08141', 'Candelaria', 10.461903, -74.879717),
        ('08', '08296', 'Galapa', 10.919033, -74.870385),
        ('08', '08372', 'Juan de Acosta', 10.83254, -75.041032),
        ('08', '08421', 'Luruaco', 10.610491, -75.14199),
        ('08', '08433', 'Malambo', 10.857086, -74.776923),
        ('08', '08436', 'Manatí', 10.449089, -74.956867),
        ('08', '08520', 'Palmar de Varela', 10.738591, -74.754765),
        ('08', '08549', 'Piojó', 10.749216, -75.107592),
        ('08', '08558', 'Polonuevo', 10.777363, -74.852981),
        ('08', '08560', 'Ponedera', 10.641779, -74.753885),
        ('08', '08573', 'Puerto Colombia', 11.015322, -74.888627),
        ('08', '08606', 'Repelón', 10.493357, -75.125534),
        ('08', '08634', 'Sabanagrande', 10.792453, -74.759496),
        ('08', '08638', 'Sabanalarga', 10.632091, -74.921256),
        ('08', '08675', 'Santa Lucía', 10.324303, -74.959204),
        ('08', '08685', 'Santo Tomás', 10.758735, -74.757859),
        ('08', '08758', 'Soledad', 10.909921, -74.786054),
        ('08', '08770', 'Suan', 10.335432, -74.881687),
        ('08', '08832', 'Tubará', 10.873586, -74.978704),
        ('08', '08849', 'Usiacurí', 10.74298, -74.976985),
        ('13', '13001', 'Cartagena de Indias', 10.385126, -75.496269),
        ('13', '13006', 'Achí', 8.570107, -74.557676),
        ('13', '13030', 'Altos del Rosario', 8.791865, -74.164905),
        ('13', '13042', 'Arenal', 8.458865, -73.941099),
        ('13', '13052', 'Arjona', 10.25666, -75.344332),
        ('13', '13062', 'Arroyohondo', 10.250075, -75.019215),
        ('13', '13074', 'Barranco de Loba', 8.947787, -74.104391),
        ('13', '13140', 'Calamar', 10.250431, -74.916144),
        ('13', '13160', 'Cantagallo', 7.378678, -73.914605),
        ('13', '13188', 'Cicuco', 9.274281, -74.645981),
        ('13', '13212', 'Córdoba', 9.586942, -74.827399),
        ('13', '13222', 'Clemencia', 10.567452, -75.328469),
        ('13', '13244', 'El Carmen de Bolívar', 9.718653, -75.121178),
        ('13', '13248', 'El Guamo', 10.030958, -74.976084),
        ('13', '13268', 'El Peñón', 8.988271, -73.949274),
        ('13', '13300', 'Hatillo de Loba', 8.956014, -74.077912),
        ('13', '13430', 'Magangué', 9.263799, -74.766742),
        ('13', '13433', 'Mahates', 10.233285, -75.191643),
        ('13', '13440', 'Margarita', 9.15784, -74.285137),
        ('13', '13442', 'María la Baja', 9.982402, -75.300516),
        ('13', '13458', 'Montecristo', 8.297234, -74.471176),
        ('13', '13468', 'Santa Cruz de Mompox', 9.244241, -74.42818),
        ('13', '13473', 'Morales', 8.276558, -73.868172),
        ('13', '13490', 'Norosí', 8.526259, -74.038003),
        ('13', '13549', 'Pinillos', 8.914947, -74.462279),
        ('13', '13580', 'Regidor', 8.666258, -73.821638),
        ('13', '13600', 'Río Viejo', 8.58795, -73.840466),
        ('13', '13620', 'San Cristóbal', 10.392836, -75.065076),
        ('13', '13647', 'San Estanislao', 10.398602, -75.153101),
        ('13', '13650', 'San Fernando', 9.214183, -74.323811),
        ('13', '13654', 'San Jacinto', 9.830275, -75.12105),
        ('13', '13655', 'San Jacinto del Cauca', 8.25158, -74.721156),
        ('13', '13657', 'San Juan Nepomuceno', 9.953751, -75.081761),
        ('13', '13667', 'San Martín de Loba', 8.937485, -74.039134),
        ('13', '13670', 'San Pablo', 7.476747, -73.924602),
        ('13', '13673', 'Santa Catalina', 10.605294, -75.287855),
        ('13', '13683', 'Santa Rosa', 10.444396, -75.369824),
        ('13', '13688', 'Santa Rosa del Sur', 7.963938, -74.052243),
        ('13', '13744', 'Simití', 7.953916, -73.947264),
        ('13', '13760', 'Soplaviento', 10.38839, -75.136404),
        ('13', '13780', 'Talaigua Nuevo', 9.30403, -74.567479),
        ('13', '13810', 'Tiquisio', 8.558666, -74.262922),
        ('13', '13836', 'Turbaco', 10.348316, -75.427249),
        ('13', '13838', 'Turbaná', 10.274585, -75.44265),
        ('13', '13873', 'Villanueva', 10.444089, -75.275613),
        ('13', '13894', 'Zambrano', 9.746306, -74.817879),
        ('20', '20001', 'Valledupar', 10.460472, -73.259398),
        ('20', '20011', 'Aguachica', 8.306811, -73.614027),
        ('20', '20013', 'Agustín Codazzi', 10.040454, -73.238389),
        ('20', '20032', 'Astrea', 9.498062, -73.975842),
        ('20', '20045', 'Becerril', 9.704404, -73.278707),
        ('20', '20060', 'Bosconia', 9.975098, -73.888761),
        ('20', '20175', 'Chimichagua', 9.25875, -73.813278),
        ('20', '20178', 'Chiriguaná', 9.361058, -73.599913),
        ('20', '20228', 'Curumaní', 9.201716, -73.540843),
        ('20', '20238', 'El Copey', 10.149883, -73.962703),
        ('20', '20250', 'El Paso', 9.668461, -73.742012),
        ('20', '20295', 'Gamarra', 8.324793, -73.737558),
        ('20', '20310', 'González', 8.389604, -73.38004),
        ('20', '20383', 'La Gloria', 8.619298, -73.80321),
        ('20', '20400', 'La Jagua de Ibirico', 9.563752, -73.334143),
        ('20', '20443', 'Manaure Balcón del Cesar', 10.390776, -73.029472),
        ('20', '20517', 'Pailitas', 8.959399, -73.625825),
        ('20', '20550', 'Pelaya', 8.689451, -73.666735),
        ('20', '20570', 'Pueblo Bello', 10.417321, -73.586211),
        ('20', '20614', 'Río de Oro', 8.292292, -73.386393),
        ('20', '20621', 'La Paz', 10.387552, -73.171365),
        ('20', '20710', 'San Alberto', 7.76111, -73.393889),
        ('20', '20750', 'San Diego', 10.333039, -73.181208),
        ('20', '20770', 'San Martín', 7.999855, -73.510914),
        ('20', '20787', 'Tamalameque', 8.861725, -73.812172),
        ('23', '23001', 'Montería', 8.759789, -75.873096),
        ('23', '23068', 'Ayapel', 8.313838, -75.146048),
        ('23', '23079', 'Buenavista', 8.221187, -75.480897),
        ('23', '23090', 'Canalete', 8.786939, -76.241476),
        ('23', '23162', 'Cereté', 8.888532, -75.796093),
        ('23', '23168', 'Chimá', 9.149698, -75.626886),
        ('23', '23182', 'Chinú', 9.105473, -75.399633),
        ('23', '23189', 'Ciénaga de Oro', 8.875794, -75.620807),
        ('23', '23300', 'Cotorra', 9.037163, -75.799216),
        ('23', '23350', 'La Apartada', 8.050125, -75.336031),
        ('23', '23417', 'Lorica', 9.240789, -75.816084),
        ('23', '23419', 'Los Córdobas', 8.892098, -76.35518),
        ('23', '23464', 'Momil', 9.240707, -75.67796),
        ('23', '23466', 'Montelíbano', 7.973777, -75.416818),
        ('23', '23500', 'Moñitos', 9.245223, -76.1291),
        ('23', '23555', 'Planeta Rica', 8.4082, -75.583241),
        ('23', '23570', 'Pueblo Nuevo', 8.504099, -75.508035),
        ('23', '23574', 'Puerto Escondido', 9.005372, -76.260411),
        ('23', '23580', 'Puerto Libertador', 7.888859, -75.671761),
        ('23', '23586', 'Purísima de la Concepción', 9.239295, -75.724987),
        ('23', '23660', 'Sahagún', 8.943048, -75.445834),
        ('23', '23670', 'San Andrés de Sotavento', 9.145448, -75.50879),
        ('23', '23672', 'San Antero', 9.376434, -75.76112),
        ('23', '23675', 'San Bernardo del Viento', 9.35247, -75.955107),
        ('23', '23678', 'San Carlos', 8.799282, -75.698799),
        ('23', '23682', 'San José de Uré', 7.787303, -75.533476),
        ('23', '23686', 'San Pelayo', 8.958436, -75.835615),
        ('23', '23807', 'Tierralta', 8.170612, -76.059797),
        ('23', '23815', 'Tuchín', 9.186625, -75.553962),
        ('23', '23855', 'Valencia', 8.255016, -76.150756),
        ('44', '44001', 'Riohacha', 11.528588, -72.911795),
        ('44', '44035', 'Albania', 11.151628, -72.61232),
        ('44', '44078', 'Barrancas', 10.958669, -72.793639),
        ('44', '44090', 'Dibulla', 11.27155, -73.307598),
        ('44', '44098', 'Distracción', 10.898414, -72.887405),
        ('44', '44110', 'El Molino', 10.653505, -72.92673),
        ('44', '44279', 'Fonseca', 10.886734, -72.846319),
        ('44', '44378', 'Hatonuevo', 11.068864, -72.75904),
        ('44', '44420', 'La Jagua del Pilar', 10.511862, -73.072638),
        ('44', '44430', 'Maicao', 11.378535, -72.242738),
        ('44', '44560', 'Manaure', 11.773767, -72.438739),
        ('44', '44650', 'San Juan del Cesar', 10.769546, -73.000629),
        ('44', '44847', 'Uribia', 11.711904, -72.265906),
        ('44', '44855', 'Urumita', 10.560169, -73.012507),
        ('44', '44874', 'Villanueva', 10.608774, -72.977583),
        ('47', '47001', 'Santa Marta', 11.204679, -74.199829),
        ('47', '47030', 'Algarrobo', 10.188059, -74.061132),
        ('47', '47053', 'Aracataca', 10.589791, -74.186702),
        ('47', '47058', 'Ariguaní', 9.847047, -74.236515),
        ('47', '47161', 'Cerro de San Antonio', 10.325531, -74.868474),
        ('47', '47170', 'Chivolo', 10.026631, -74.622242),
        ('47', '47189', 'Ciénaga', 11.006654, -74.241286),
        ('47', '47205', 'Concordia', 10.257314, -74.83303),
        ('47', '47245', 'El Banco', 9.008503, -73.97437),
        ('47', '47258', 'El Piñón', 10.402781, -74.823094),
        ('47', '47268', 'El Retén', 10.610488, -74.268444),
        ('47', '47288', 'Fundación', 10.514146, -74.191453),
        ('47', '47318', 'Guamal', 9.144354, -74.223689),
        ('47', '47460', 'Nueva Granada', 9.80186, -74.391841),
        ('47', '47541', 'Pedraza', 10.18825, -74.9154),
        ('47', '47545', 'Pijiño del Carmen', 9.331922, -74.459034),
        ('47', '47551', 'Pivijay', 10.460707, -74.613312),
        ('47', '47555', 'Plato', 9.796713, -74.784549),
        ('47', '47570', 'Puebloviejo', 10.994766, -74.28253),
        ('47', '47605', 'Remolino', 10.701952, -74.716172),
        ('47', '47660', 'Sabanas de San Ángel', 10.032536, -74.213946),
        ('47', '47675', 'Salamina', 10.491229, -74.794189),
        ('47', '47692', 'San Sebastián de Buenavista', 9.241656, -74.351498),
        ('47', '47703', 'San Zenón', 9.245061, -74.498992),
        ('47', '47707', 'Santa Ana', 9.324294, -74.566845),
        ('47', '47720', 'Santa Bárbara de Pinto', 9.432263, -74.704667),
        ('47', '47745', 'Sitionuevo', 10.775285, -74.720021),
        ('47', '47798', 'Tenerife', 9.898273, -74.859783),
        ('47', '47960', 'Zapayán', 10.168297, -74.716878),
        ('47', '47980', 'Zona Bananera', 10.763024, -74.140091),
        ('70', '70001', 'Sincelejo', 9.302322, -75.395445),
        ('70', '70110', 'Buenavista', 9.319794, -74.972827),
        ('70', '70124', 'Caimito', 8.789324, -75.117141),
        ('70', '70204', 'Colosó', 9.494192, -75.353256),
        ('70', '70215', 'Corozal', 9.318749, -75.293048),
        ('70', '70221', 'Coveñas', 9.402779, -75.680158),
        ('70', '70230', 'Chalán', 9.545352, -75.312697),
        ('70', '70233', 'El Roble', 9.100647, -75.198378),
        ('70', '70235', 'Galeras', 9.160379, -75.04959),
        ('70', '70265', 'Guaranda', 8.468556, -74.537749),
        ('70', '70400', 'La Unión', 8.853975, -75.276056),
        ('70', '70418', 'Los Palmitos', 9.380269, -75.268716),
        ('70', '70429', 'Majagual', 8.541163, -74.628077),
        ('70', '70473', 'Morroa', 9.331395, -75.305949),
        ('70', '70508', 'Ovejas', 9.527176, -75.229037),
        ('70', '70523', 'Palmito', 9.333157, -75.541264),
        ('70', '70670', 'Sampués', 9.183193, -75.380222),
        ('70', '70678', 'San Benito Abad', 8.930108, -75.031089),
        ('70', '70702', 'San Juan de Betulia', 9.273066, -75.243565),
        ('70', '70708', 'San Marcos', 8.661774, -75.133831),
        ('70', '70713', 'San Onofre', 9.736955, -75.522398),
        ('70', '70717', 'San Pedro', 9.39625, -75.063647),
        ('70', '70742', 'San Luis de Sincé', 9.244308, -75.145999),
        ('70', '70771', 'Sucre', 8.811737, -74.723175),
        ('70', '70820', 'Santiago de Tolú', 9.525387, -75.581112),
        ('70', '70823', 'San José de Toluviejo', 9.451819, -75.44085),
        ('88', '88001', 'San Andrés', 12.578108, -81.707181),
        ('88', '88564', 'Providencia', 13.373185, -81.368386)
)
INSERT INTO municipalities (department_id, dane_code, name, latitude, longitude)
SELECT department.id, seed.dane_code, seed.name, seed.latitude, seed.longitude
FROM municipality_seed seed
JOIN departments department ON department.dane_code = seed.department_dane_code
ON CONFLICT (dane_code) DO UPDATE
SET department_id = EXCLUDED.department_id,
    name = EXCLUDED.name,
    latitude = EXCLUDED.latitude,
    longitude = EXCLUDED.longitude,
    updated_at = CURRENT_TIMESTAMP;

-- Los agregados territoriales filtran por año y la aplicabilidad ODS busca el
-- último hecho de un tipo por proyecto. Los índices simples por project_id de
-- V1 siguen sirviendo a otras lecturas, pero no cubren esas ordenaciones.
CREATE INDEX idx_projects_year ON projects (year);
CREATE INDEX idx_project_reviews_applicable_sdg
    ON project_reviews (project_id, decision, reviewed_at DESC, id DESC);
CREATE INDEX idx_project_status_history_applicable_sdg
    ON project_status_history (project_id, new_status, created_at DESC, id DESC);

-- Frontera de lectura del bloque territorial. Las consultas Java de este
-- módulo solo conocen estas vistas: ninguna entidad ni tabla de escritura de
-- project, taxonomy, geo, attachment, user u ods cruza el límite del módulo.
CREATE VIEW territorial_project_read AS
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
       ) AS publication_visible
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

CREATE VIEW territorial_account_read AS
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
       ) AS administrator
FROM users cuenta;

CREATE VIEW territorial_public_attachment_read AS
SELECT adjunto.project_id,
       adjunto.id,
       adjunto.original_name,
       adjunto.size
FROM attachments adjunto
JOIN territorial_project_read proyecto ON proyecto.id = adjunto.project_id
WHERE adjunto.is_public
  AND adjunto.deleted_at IS NULL
  AND proyecto.publication_visible;

-- Una sola definición de «evento aplicable» para el módulo ODS y los
-- indicadores. No es sencillamente el último evento: una aprobación revertida
-- es auditoría histórica y no valida la versión que esté vigente después.
CREATE VIEW applicable_sdg_validation_event_read AS
SELECT evento.id AS event_id,
       evento.declaration_id,
       evento.created_at,
       COALESCE(revision.reviewer_id, publicacion.changed_by) AS actor_id,
       actor.full_name AS actor_name,
       CASE WHEN evento.project_review_id IS NOT NULL
            THEN 'revision' ELSE 'publicacion' END AS via,
       CASE WHEN evento.project_review_id IS NOT NULL
            THEN NOT revision.automated ELSE NOT publicacion.automated END AS human
FROM project_sdg_validation_events evento
JOIN project_sdg_declarations declaracion ON declaracion.id = evento.declaration_id
JOIN projects proyecto ON proyecto.id = declaracion.project_id
LEFT JOIN project_reviews revision ON revision.id = evento.project_review_id
LEFT JOIN project_status_history publicacion
       ON publicacion.id = evento.publication_history_id
JOIN users actor
  ON actor.id = COALESCE(revision.reviewer_id, publicacion.changed_by)
WHERE evento.declaration_id = declaracion.id
  AND (
        (proyecto.status = 'devuelto'
         AND revision.id = (
             SELECT ultima.id
             FROM project_reviews ultima
             WHERE ultima.project_id = proyecto.id
               AND ultima.decision = 'devuelto'
             ORDER BY ultima.reviewed_at DESC, ultima.id DESC
             LIMIT 1
         ))
     OR (proyecto.status IN ('aprobado', 'publicado')
         AND (
             revision.id = (
                 SELECT aprobacion.id
                 FROM project_reviews aprobacion
                 WHERE aprobacion.project_id = proyecto.id
                   AND aprobacion.decision = 'aprobado'
                 ORDER BY aprobacion.reviewed_at DESC, aprobacion.id DESC
                 LIMIT 1
             )
             OR (
                 publicacion.id = (
                     SELECT publicada.id
                     FROM project_status_history publicada
                     WHERE publicada.project_id = proyecto.id
                       AND publicada.new_status = 'publicado'
                     ORDER BY publicada.created_at DESC, publicada.id DESC
                     LIMIT 1
                 )
                 AND publicacion.created_at >= COALESCE((
                     SELECT aprobacion.reviewed_at
                     FROM project_reviews aprobacion
                     WHERE aprobacion.project_id = proyecto.id
                       AND aprobacion.decision = 'aprobado'
                     ORDER BY aprobacion.reviewed_at DESC, aprobacion.id DESC
                     LIMIT 1
                 ), '-infinity'::timestamptz)
             )
         ))
  );

CREATE VIEW territorial_sdg_declaration_read AS
SELECT declaracion.project_id,
       declaracion.id AS declaration_id,
       COALESCE(
           evento.human
           AND proyecto.status IN ('aprobado', 'publicado')
           AND EXISTS (
               SELECT 1
               FROM project_sdg_contributions contribucion
               WHERE contribucion.declaration_id = declaracion.id
           )
           AND NOT EXISTS (
               SELECT 1
               FROM project_sdg_contributions contribucion
               WHERE contribucion.declaration_id = declaracion.id
                 AND NOT EXISTS (
                     SELECT 1
                     FROM project_sdg_validation_results resultado
                     WHERE resultado.validation_event_id = evento.event_id
                       AND resultado.contribution_id = contribucion.id
                       AND resultado.result = 'validada'
                 )
           ),
           FALSE
       ) AS validated
FROM project_sdg_declarations declaracion
JOIN projects proyecto ON proyecto.id = declaracion.project_id
LEFT JOIN LATERAL (
    SELECT aplicable.event_id,
           aplicable.human
    FROM applicable_sdg_validation_event_read aplicable
    WHERE aplicable.declaration_id = declaracion.id
    ORDER BY aplicable.created_at DESC, aplicable.event_id DESC
    LIMIT 1
) evento ON TRUE
WHERE declaracion.superseded_at IS NULL;

CREATE VIEW territorial_validated_sdg_contribution_read AS
SELECT declaracion.project_id,
       contribucion.id AS contribution_id,
       contribucion.sdg_number,
       ods.name_es AS sdg_name,
       ods.color_hex AS sdg_color,
       contribucion.contribution,
       contribucion.primary_contribution,
       contribucion.automated
FROM territorial_sdg_declaration_read declaracion
JOIN project_sdg_contributions contribucion
  ON contribucion.declaration_id = declaracion.declaration_id
JOIN sustainable_development_goals ods ON ods.number = contribucion.sdg_number
WHERE declaracion.validated;

COMMENT ON VIEW territorial_project_read IS
    'Frontera escalar de solo lectura para mapa, calor, filtros y ficha territorial.';
COMMENT ON VIEW applicable_sdg_validation_event_read IS
    'Única definición del evento ODS aplicable al estado vigente del proyecto.';
COMMENT ON VIEW territorial_sdg_declaration_read IS
    'Declaración ODS vigente y si su evento aplicable valida todas sus contribuciones.';
