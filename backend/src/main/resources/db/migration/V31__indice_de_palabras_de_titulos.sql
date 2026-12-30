-- M4.B: candidatos de posible duplicado por palabras del título.
--
-- El índice de prefijo de V20 resuelve títulos que empiezan igual, pero no
-- puede encontrar «Diseño del sistema de agua» cuando el publicado se llama
-- «Sistema de agua: diseño». Compararlos después en Java no arregla la fila
-- que la consulta nunca trajo.
--
-- Esta función conserva la misma normalización canónica de V20 y solo añade la
-- representación que necesita la operación de conjuntos: palabras distintas,
-- ordenadas para que una misma entrada produzca siempre el mismo array. GIN
-- sobre arrays pertenece al núcleo de PostgreSQL; no introduce pg_trgm ni otra
-- extensión que pueda faltar en la base gestionada de producción.
CREATE FUNCTION ideario_palabras_distintas(texto TEXT) RETURNS TEXT[]
    LANGUAGE sql
    IMMUTABLE
    PARALLEL SAFE
    STRICT
    RETURN (
        SELECT COALESCE(array_agg(palabra ORDER BY palabra), ARRAY[]::TEXT[])
        FROM (
            SELECT DISTINCT palabra
            FROM regexp_split_to_table(
                ideario_normaliza(texto), '[^[:alnum:]]+') AS palabra
            WHERE palabra <> ''
              -- Artículos y conectores no hacen parecidos dos proyectos y sí
              -- convierten casi todo el banco en candidato de «de» o «para».
              AND palabra NOT IN (
                  'a', 'al', 'con', 'de', 'del', 'el', 'en', 'la', 'las',
                  'los', 'o', 'para', 'por', 'un', 'una', 'unas', 'unos', 'y'
              )
        ) AS palabras_distintas
    );

COMMENT ON FUNCTION ideario_palabras_distintas(TEXT) IS
    'Palabras significativas y distintas del texto normalizado; base indexable del parecido de títulos.';

-- `&&` pregunta si dos títulos comparten al menos una palabra. El índice hace
-- esa preselección antes de calcular Jaccard y evita recorrer los títulos que
-- no tienen ninguna posibilidad de producir un porcentaje mayor que cero.
CREATE INDEX idx_projects_titulo_palabras
    ON projects USING GIN (ideario_palabras_distintas(title));
