-- Toda clave foránea del esquema borra con RESTRICT, y hay una prueba que lo
-- vigila comparando el total de foráneas con el de restrictivas. La que V18
-- creó entre `departments` y `regions` se quedó con la regla por omisión, que en
-- PostgreSQL es NO ACTION: se comporta casi igual, pero rompe la invariante y
-- deja de ser evidente al leer el esquema que una región con departamentos no
-- se puede borrar.
--
-- Se arregla en una migración aparte y no editando V18 a propósito: V18 ya está
-- aplicada en los entornos que la han corrido, y cambiarla ahora rompería su
-- suma de comprobación de Flyway.

ALTER TABLE departments DROP CONSTRAINT fk_departments_region;

ALTER TABLE departments ADD CONSTRAINT fk_departments_region
    FOREIGN KEY (region_id) REFERENCES regions (id) ON DELETE RESTRICT;
