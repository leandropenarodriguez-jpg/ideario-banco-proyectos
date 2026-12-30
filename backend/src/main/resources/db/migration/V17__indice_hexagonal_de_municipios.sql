-- Rejilla hexagonal del mapa de calor.
--
-- El índice se guarda en `municipalities` y no en `projects`, y eso es lo que
-- hace barata toda la operación: un proyecto se ancla al centroide de su
-- municipio, así que todos los de un mismo municipio caen forzosamente en el
-- mismo hexágono. Calcularlo por proyecto repetiría el mismo valor miles de
-- veces y habría que recalcularlo en cada alta; calcularlo por municipio son
-- 197 filas que no se mueven.
--
-- Una columna por resolución en vez de una tabla aparte: son cuatro valores de
-- cardinalidad fija que nacen y mueren con el municipio, y una tabla añadiría
-- una unión a la consulta más caliente del mapa sin ganar nada.
--
-- Se dejan NULL a propósito. Los rellena `RellenoDelIndiceHexagonal` al
-- arrancar, usando la misma clase de dominio que usa todo lo demás: replicar
-- aquí la trigonometría dejaría dos verdades que pueden discrepar, y la que
-- está en Java es la que tiene pruebas.

ALTER TABLE municipalities
    ADD COLUMN hex_regional VARCHAR(24),
    ADD COLUMN hex_departamental VARCHAR(24),
    ADD COLUMN hex_municipal VARCHAR(24),
    ADD COLUMN hex_detalle VARCHAR(24);

-- El agregado del calor agrupa por una de estas cuatro columnas según el zoom,
-- siempre sobre el conjunto ya filtrado por permisos. Sin índice, cada consulta
-- recorrería la tabla entera de municipios por cada nivel de zoom.
CREATE INDEX idx_municipalities_hex_regional ON municipalities (hex_regional);
CREATE INDEX idx_municipalities_hex_departamental ON municipalities (hex_departamental);
CREATE INDEX idx_municipalities_hex_municipal ON municipalities (hex_municipal);
CREATE INDEX idx_municipalities_hex_detalle ON municipalities (hex_detalle);

COMMENT ON COLUMN municipalities.hex_regional IS
    'Hexágono de ~50 km. Lo calcula RejillaHexagonal, no SQL: la trigonometría '
    'vive en un solo sitio y ese sitio tiene pruebas.';
