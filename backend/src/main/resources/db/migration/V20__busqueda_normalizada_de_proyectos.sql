-- Bloque 1.D: base del buscador de proyectos.
--
-- Buscar «cienaga» tiene que encontrar «Ciénaga», y buscar «SANTA MARTA» tiene
-- que encontrar «Santa Marta». Eso exige comparar sobre una forma normalizada
-- del texto, y hacerlo con una función propia y no con `unaccent`.
--
-- Por qué no `unaccent`. Es una extensión: hay que poder crearla, y en una base
-- gestionada (Azure Database for PostgreSQL, que es a donde va esto) eso depende
-- de que el proveedor la tenga en su lista de permitidas. Y aunque estuviera,
-- `unaccent(text)` se declara STABLE y no IMMUTABLE —su resultado depende del
-- diccionario instalado—, así que no se puede indexar sin envolverla en otra
-- función mintiendo sobre su volatilidad. `translate` no tiene ninguno de los
-- dos problemas: es del núcleo y es inmutable de verdad.
--
-- El mapa cubre las dos cajas y no solo la minúscula. Podría bastar con
-- minusculizar primero, pero `lower()` solo pliega los acentuados si la base
-- corre con una intercalación consciente del idioma; bajo `C` dejaría pasar la
-- «Á». Traducir antes y minusculizar después deja el resultado igual sea cual
-- sea la intercalación de la base.
CREATE FUNCTION ideario_normaliza(texto TEXT) RETURNS TEXT
    LANGUAGE sql
    IMMUTABLE
    PARALLEL SAFE
    STRICT
    RETURN lower(translate(
        texto,
        'áàäâãéèëêíìïîóòöôõúùüûñçÁÀÄÂÃÉÈËÊÍÌÏÎÓÒÖÔÕÚÙÜÛÑÇ',
        'aaaaaeeeeiiiiooooouuuuncaaaaaeeeeiiiiooooouuuunc'));

COMMENT ON FUNCTION ideario_normaliza(TEXT) IS
    'Minúsculas y sin tildes. Forma canónica para comparar texto en las búsquedas.';

-- Índices sobre la forma normalizada, no sobre la columna: un índice sobre
-- `title` no sirve de nada cuando la consulta compara `ideario_normaliza(title)`,
-- porque para el planificador son dos expresiones distintas.
--
-- `text_pattern_ops` en lugar de la clase por defecto porque es la que permite
-- resolver `LIKE 'texto%'` con el índice cuando la base no corre con
-- intercalación C. Cubre además la igualdad, que es el escalón más alto del
-- ranking: buscar un código de proyecto entero se resuelve por índice.
--
-- Los escalones de «contiene» (`LIKE '%texto%'`) siguen recorriendo la tabla:
-- eso pide `pg_trgm`, que es otra vez una extensión. No se añade ahora porque
-- el catálogo se cuenta en decenas y el recorrido cuesta menos que la
-- dependencia. Si llegara a decenas de miles, el cambio es añadir un índice
-- GIN con `gin_trgm_ops` sobre esta misma expresión: ni la consulta ni el
-- código Java tienen que cambiar.
CREATE INDEX idx_projects_titulo_normalizado
    ON projects (ideario_normaliza(title) text_pattern_ops);

CREATE INDEX idx_projects_codigo_normalizado
    ON projects (ideario_normaliza(code) text_pattern_ops);
