package com.ideario.banco.taxonomy.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class LimiteDeCargaConfig {

    /**
     * Se registra como filtro de servlet y no dentro de la cadena de seguridad:
     * corre después de ella, así que una petición sin token recibe su 401 antes
     * de que el tope actúe.
     */
    @Bean
    FilterRegistrationBean<LimiteDeCuerpoDeCargaFilter> limiteDeCuerpoDeCarga(
            ObjectMapper objectMapper) {
        FilterRegistrationBean<LimiteDeCuerpoDeCargaFilter> registro =
                new FilterRegistrationBean<>(new LimiteDeCuerpoDeCargaFilter(objectMapper));
        registro.addUrlPatterns(
                LimiteDeCuerpoDeCargaFilter.PREFIJO_DE_CARGAS,
                LimiteDeCuerpoDeCargaFilter.PREFIJO_DE_CARGAS + "/*");
        return registro;
    }
}
