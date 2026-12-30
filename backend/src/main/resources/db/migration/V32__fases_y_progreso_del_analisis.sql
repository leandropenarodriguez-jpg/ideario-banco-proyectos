-- ---------------------------------------------------------------------------
-- M5: en qué punto va un análisis, y cómo rescatar los que se quedaron colgados.
--
-- Hasta ahora `project_analyses.status` distinguía cinco estados, pero dentro de
-- `en_proceso` no había nada: un análisis que tarda entre siete y diez minutos
-- era una rueda girando. Estas cuatro columnas son la diferencia entre «está
-- trabajando» y «no sé si sigue vivo».
--
-- Y esa segunda pregunta no es cosmética. Hoy, si el proceso muere con un
-- análisis en vuelo, la fila se queda en `en_proceso` para siempre y
-- `AnalisisDeProyectoService.lanzar` rechaza cualquier reanálisis de ese
-- proyecto —comprueba que el anterior haya terminado—. Ese proyecto no se puede
-- volver a analizar nunca más sin tocar la base a mano. La barrida que rescata
-- esas filas necesita saber cuándo dieron señales de vida por última vez, y de
-- ahí sale `last_heartbeat_at`.
-- ---------------------------------------------------------------------------

ALTER TABLE project_analyses
    -- Nula salvo mientras el análisis corre. Las fases son las dos únicas partes
    -- que tardan y cuyo tamaño se conoce de antemano: cuántos documentos hay que
    -- extraer, y cuántos bloques hay que evaluar. Todo lo demás del flujo es
    -- instantáneo y anunciarlo como fase daría un porcentaje que salta.
    ADD COLUMN current_phase VARCHAR(20),
    ADD COLUMN phase_total INTEGER,
    ADD COLUMN phase_done INTEGER,
    -- Última señal de vida. Se actualiza en cada avance, no solo al empezar:
    -- medir contra `started_at` confundiría un análisis lento con uno abandonado,
    -- y los hay que legítimamente tardan diez minutos.
    ADD COLUMN last_heartbeat_at TIMESTAMPTZ;

ALTER TABLE project_analyses
    ADD CONSTRAINT ck_project_analyses_current_phase CHECK (
        current_phase IS NULL OR current_phase IN ('extraccion', 'evaluacion')
    ),
    -- El progreso solo tiene sentido acompañado de su denominador, y al revés.
    -- Media pareja describiría un «3 de nada» que ninguna pantalla sabe pintar.
    ADD CONSTRAINT ck_project_analyses_progreso_completo CHECK (
        (phase_total IS NULL) = (phase_done IS NULL)
    ),
    -- Un progreso que supera su total es un contador roto, y en pantalla es un
    -- 140 %. Que la base lo impida evita que un fallo de conteo llegue al
    -- usuario disfrazado de dato.
    ADD CONSTRAINT ck_project_analyses_progreso_en_rango CHECK (
        phase_done IS NULL
        OR (phase_done >= 0 AND phase_total >= 0 AND phase_done <= phase_total)
    );

-- La barrida busca exactamente por esto: análisis en proceso cuyo latido es
-- viejo. Sin el índice recorrería la tabla entera de análisis en cada pasada, y
-- esa tabla solo crece.
CREATE INDEX idx_project_analyses_colgados
    ON project_analyses (last_heartbeat_at)
    WHERE status = 'en_proceso';

COMMENT ON COLUMN project_analyses.last_heartbeat_at IS
    'Última señal de vida del proceso que ejecuta el análisis. Es lo que permite '
    'distinguir uno lento de uno abandonado, y sin ello un proceso caído deja el '
    'proyecto sin poder reanalizarse nunca.';
