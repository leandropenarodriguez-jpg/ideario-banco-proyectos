-- El paso donde el autor sitúa su proyecto en el mapa.
--
-- Hasta aquí nadie podía decir dónde ocurre un proyecto más allá de elegir un
-- municipio en una lista: los puntos que se veían en el mapa territorial solo
-- podían venir del sembrador de demostración. El paso nuevo es lo que convierte
-- la ubicación en un dato del autor.
--
-- Es exactamente el caso que V23 anticipó al guardar la clave del paso y no su
-- número: insertar «punto» en cuarto lugar no toca ni una fila, porque ningún
-- borrador guardó nunca un 4 que ahora significaría otra cosa. Solo hay que
-- ampliar el CHECK, que es la última barrera para quien escriba por fuera de la
-- aplicación.
ALTER TABLE projects
    DROP CONSTRAINT chk_projects_draft_step;

ALTER TABLE projects
    ADD CONSTRAINT chk_projects_draft_step CHECK (draft_step IN (
        'identificacion',
        'formulacion',
        'ubicacion',
        'punto',
        'documentos',
        'envio'
    ));
