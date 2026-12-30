package com.ideario.banco.shared.config;

import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class JacksonConfig {

    /**
     * Todo identificador viaja como texto: JavaScript pierde precisión por
     * encima de 2^53 y los identificadores son {@code bigint}. Se aplica al
     * tipo envuelto {@code Long}, no al primitivo {@code long}, para que los
     * conteos y tamaños declarados como {@code int}/{@code long} sigan
     * serializándose como números.
     */
    @Bean
    Jackson2ObjectMapperBuilderCustomizer identificadoresComoTexto() {
        return builder -> builder.serializerByType(Long.class, ToStringSerializer.instance);
    }
}
