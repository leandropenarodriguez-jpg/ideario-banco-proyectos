-- Bloque 9.C: dónde se quedó el autor dentro de su borrador.
--
-- La marca vive en la fila del proyecto y no en la sesión ni en el navegador. Un
-- borrador es del autor, no del portátil desde el que lo escribió: cerrar sesión,
-- cambiar de equipo o volver dos semanas después tiene que devolverlo al mismo
-- sitio. Guardarlo en el cliente hacía que el mismo borrador se abriera en un
-- paso distinto según desde dónde se abriera, que es la clase de incoherencia
-- que nadie reporta y todo el mundo sufre.
--
-- Se guarda la **clave** del paso y no su número. Un SMALLINT parece más barato
-- hasta el día en que se inserta un paso nuevo en tercer lugar: entonces todos
-- los «4» de la tabla pasan a significar otra cosa a la vez y no hay forma de
-- distinguir los que ya estaban de los que se escribieron después. Con la clave,
-- insertar un paso no toca ni una fila, y quitarlo obliga a decidir en su
-- migración a dónde va cada borrador afectado, que es justo la decisión que no
-- debe tomarse por accidente.
--
-- El CHECK repite la lista del enum a propósito: es la última barrera y la única
-- que sigue en pie si alguien escribe por fuera de la aplicación.
ALTER TABLE projects
    ADD COLUMN draft_step VARCHAR(20) NOT NULL DEFAULT 'identificacion';

ALTER TABLE projects
    ADD CONSTRAINT chk_projects_draft_step CHECK (draft_step IN (
        'identificacion',
        'formulacion',
        'ubicacion',
        'documentos',
        'envio'
    ));

COMMENT ON COLUMN projects.draft_step IS
    'Paso del formulario en el que el autor dejó su borrador. Marcador de lectura, no estado del flujo.';

-- Los proyectos que ya existen se quedan en el primer paso, que es lo único
-- cierto: de ellos no se guardó nunca por dónde iban. Repartirlos por su estado
-- —los enviados al último paso, los borradores a la mitad— pondría en la
-- pantalla un dato que nadie midió, y un «Paso 4 de 5» inventado es peor que no
-- enseñar ninguno.
