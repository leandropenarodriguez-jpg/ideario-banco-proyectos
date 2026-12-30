package com.ideario.banco.analysis.service;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Registra los topes de extracción como bean.
 *
 * <p>Van aparte de {@code AnalisisProperties} a propósito: aquella configura el
 * proveedor de modelo y estos protegen el proceso de leer documentos. Son cosas
 * distintas y mezclarlas haría que quitar la clave del modelo pareciera afectar
 * a las defensas.
 */
@Configuration
public class ExtraccionConfig {

    @Bean
    LimitesDeExtraccion limitesDeExtraccion() {
        return LimitesDeExtraccion.porDefecto();
    }
}
