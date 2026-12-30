package com.ideario.banco.territorial.service;

import com.ideario.banco.territorial.domain.RejillaHexagonal;
import com.ideario.banco.territorial.domain.ResolucionHexagonal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Rellena el índice hexagonal de los municipios que aún no lo tienen.
 *
 * <p>Existe porque la trigonometría de la rejilla vive en {@link
 * RejillaHexagonal} y ahí es donde tiene pruebas. Escribirla también en SQL
 * dentro de la migración habría dejado <strong>dos verdades capaces de
 * discrepar</strong>: el día que se ajuste una resolución, la migración ya
 * aplicada seguiría diciendo lo de antes y nadie se enteraría hasta ver una
 * mancha en el sitio equivocado.
 *
 * <p>Es <strong>idempotente</strong>: solo toca las filas con el índice a nulo.
 * Arrancar dos veces no reescribe nada, y un municipio nuevo se rellena en el
 * siguiente arranque sin intervención.
 *
 * <p>Corre al terminar el arranque y no en la migración porque necesita el
 * dominio de la aplicación, que en tiempo de Flyway todavía no existe.
 */
@Component
public class RellenoDelIndiceHexagonal {

    private static final Logger LOGGER = LoggerFactory.getLogger(RellenoDelIndiceHexagonal.class);

    private final JdbcTemplate jdbcTemplate;

    public RellenoDelIndiceHexagonal(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void rellenar() {
        var pendientes = jdbcTemplate.queryForList("""
                SELECT id, latitude, longitude
                FROM municipalities
                WHERE hex_regional IS NULL
                """);

        if (pendientes.isEmpty()) {
            return;
        }

        for (var fila : pendientes) {
            double latitud = ((Number) fila.get("latitude")).doubleValue();
            double longitud = ((Number) fila.get("longitude")).doubleValue();

            jdbcTemplate.update("""
                    UPDATE municipalities
                    SET hex_regional = ?, hex_departamental = ?,
                        hex_municipal = ?, hex_detalle = ?
                    WHERE id = ?
                    """,
                    RejillaHexagonal.indice(latitud, longitud, ResolucionHexagonal.REGIONAL),
                    RejillaHexagonal.indice(latitud, longitud, ResolucionHexagonal.DEPARTAMENTAL),
                    RejillaHexagonal.indice(latitud, longitud, ResolucionHexagonal.MUNICIPAL),
                    RejillaHexagonal.indice(latitud, longitud, ResolucionHexagonal.DETALLE),
                    fila.get("id"));
        }

        LOGGER.info("Índice hexagonal calculado para {} municipios", pendientes.size());
    }
}
