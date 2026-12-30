package com.ideario.banco.territorial.config;

import com.ideario.banco.territorial.domain.AgrupacionOds;
import com.ideario.banco.territorial.domain.EstadoTerritorial;
import com.ideario.banco.territorial.domain.TipoFiltroTerritorial;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;

@Configuration
public class ConversoresTerritoriales {

    @Bean
    Converter<String, EstadoTerritorial> estadoTerritorialConverter() {
        return EstadoTerritorial::desde;
    }

    @Bean
    Converter<String, TipoFiltroTerritorial> tipoFiltroTerritorialConverter() {
        return TipoFiltroTerritorial::desde;
    }

    @Bean
    Converter<String, AgrupacionOds> agrupacionOdsConverter() {
        return AgrupacionOds::desde;
    }
}
