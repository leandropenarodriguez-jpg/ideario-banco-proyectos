package com.ideario.banco.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Aporta el motor determinista al contexto de una prueba de API.
 *
 * <p>Solo lo importan las pruebas del análisis. El resto de la suite sigue
 * levantando con el motor deshabilitado, que es lo que ocurre de verdad cuando
 * no hay clave configurada.
 */
@TestConfiguration
public class MotorDeterministaDePruebas {

    @Bean
    @Primary
    MotorDeAnalisisDeterminista motorDeterminista() {
        return new MotorDeAnalisisDeterminista();
    }
}
