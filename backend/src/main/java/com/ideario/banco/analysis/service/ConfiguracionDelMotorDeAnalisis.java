package com.ideario.banco.analysis.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ideario.banco.shared.config.AnalisisProperties;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Decide con qué motor arranca el sistema.
 *
 * <p>Es <strong>una sola</strong> definición de bean y no dos condicionales
 * excluyentes: dos {@code @Bean} compitiendo por el mismo tipo dejarían cuál
 * gana a merced del orden en que Spring procese las clases de configuración, y
 * el modo en que se equivocaría —analizar de verdad cuando se creía deshabilitado,
 * o al revés— no es de los que se notan a tiempo.
 *
 * <p>El {@code @ConditionalOnMissingBean} sigue ahí para que una prueba pueda
 * aportar su propio motor sin tocar configuración.
 */
@Configuration
public class ConfiguracionDelMotorDeAnalisis {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(ConfiguracionDelMotorDeAnalisis.class);

    /**
     * Primera espera del reintento. No sale de la configuración a propósito: es
     * una constante de comportamiento, y ofrecerla como perilla invitaría a
     * subirla hasta convertir cada fallo en un minuto de espera.
     */
    private static final Duration ESPERA_BASE = Duration.ofMillis(500);

    @Bean
    @ConditionalOnMissingBean(MotorDeAnalisis.class)
    MotorDeAnalisis motorDeAnalisis(
            AnalisisProperties propiedades, ObjectMapper objectMapper) {

        if (!propiedades.tieneProveedor()) {
            LOGGER.info("Motor de análisis sin proveedor. {}",
                    MotorDeshabilitado.motivoDe(propiedades));
            return MotorDeshabilitado.porFaltaDeConfiguracion(propiedades);
        }

        LOGGER.info("Motor de análisis conectado. Modelo {}, hasta {} reintentos, "
                        + "cortafuegos a los {} fallos seguidos.",
                propiedades.modelo(), propiedades.maxReintentos(),
                propiedades.fallosParaAbrirCortafuegos());

        return MotorResiliente.deProduccion(
                new AdaptadorHttpDelMotor(propiedades, objectMapper),
                propiedades.maxReintentos(),
                ESPERA_BASE,
                propiedades.fallosParaAbrirCortafuegos(),
                propiedades.descansoDelCortafuegos());
    }
}
