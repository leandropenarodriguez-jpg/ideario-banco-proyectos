package com.ideario.banco.territorial.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ideario.banco.support.IntegracionApiTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

class LimiteTerritorialPublicoTest extends IntegracionApiTest {

    private static final int TECHO = 3;

    @DynamicPropertySource
    static void limiteEstrecho(DynamicPropertyRegistry registro) {
        registro.add("app.security.rate-limit-publico.max-attempts", () -> TECHO);
    }

    @BeforeEach
    void limpiar() {
        datos.limpiar();
    }

    @Test
    void mapaEIndicadoresCompartenElPresupuestoPublicoSinAbrirOtro() throws Exception {
        mockMvc.perform(get("/api/v1/mapa/configuracion")).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/mapa/municipios")).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/ods/indicadores")).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/mapa/filtros").param("tipo", "estado"))
                .andExpect(status().isTooManyRequests());
    }
}
