-- Bloque 2.C · El aviso que faltaba: lo que lleva parado demasiado.
--
-- Es un tipo propio y no se reutiliza `proyecto_en_bandeja`. Significan cosas
-- distintas —«entró algo nuevo» frente a «esto lleva parado»— y mezclarlas haría
-- que la campana dijera una por otra. Un aviso que miente se deja de leer.

ALTER TABLE user_notifications
    DROP CONSTRAINT ck_user_notifications_type;

ALTER TABLE user_notifications
    ADD CONSTRAINT ck_user_notifications_type CHECK (type IN (
        -- Para el autor
        'proyecto_devuelto', 'proyecto_aprobado', 'proyecto_rechazado',
        'proyecto_publicado', 'publicacion_retirada', 'observacion_nueva',
        -- Para el administrador
        'proyecto_en_bandeja', 'cuenta_por_aprobar', 'espera_excesiva',
        -- Para el nivel superior
        'decision_reversible', 'autoaprobacion_registrada'
    ));

-- El aviso se emite una sola vez por proyecto: la tarea corre a diario y sin
-- esto repetiría el mismo aviso cada mañana mientras el proyecto siguiera
-- parado, que es la forma más rápida de que nadie vuelva a mirar la campana.
-- El índice es el que hace barata esa comprobación.
CREATE INDEX idx_user_notifications_espera_excesiva
    ON user_notifications (project_id)
    WHERE type = 'espera_excesiva';
