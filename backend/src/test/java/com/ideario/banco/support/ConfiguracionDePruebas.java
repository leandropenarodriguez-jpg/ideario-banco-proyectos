package com.ideario.banco.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

@TestConfiguration
public class ConfiguracionDePruebas {

    @Bean
    FabricaDeDatosDePrueba fabricaDeDatosDePrueba(
            JdbcTemplate jdbcTemplate, PasswordEncoder passwordEncoder) {
        return new FabricaDeDatosDePrueba(jdbcTemplate, passwordEncoder);
    }

    /**
     * Sustituye el adaptador de S3 solo en las pruebas de API. El sembrador no
     * importa esta configuración, así que sigue verificándose contra un MinIO
     * real.
     */
    @Bean
    @Primary
    AlmacenamientoEnMemoria almacenamientoEnMemoria() {
        return new AlmacenamientoEnMemoria();
    }
}
