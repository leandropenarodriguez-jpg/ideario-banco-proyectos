package com.ideario.banco.geo.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ideario.banco.support.IntegracionApiTest;
import org.junit.jupiter.api.Test;

/**
 * El árbol territorial que alimenta el filtro de zona.
 *
 * <p>No monta datos: la geografía viene de las migraciones, y eso es justo lo que
 * se comprueba. El orden es el de {@code display_order}, de norte a sur, así que
 * se puede afirmar por posición.
 */
class TerritorioApiTest extends IntegracionApiTest {

    @Test
    void traeLasSeisRegionesYSoloElCaribeHabilitada() throws Exception {
        mockMvc.perform(get("/api/v1/geo/territorio"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.regiones.length()").value(6))
                .andExpect(jsonPath("$.regiones[0].clave").value("caribe"))
                .andExpect(jsonPath("$.regiones[0].habilitada").value(true))
                .andExpect(jsonPath("$.regiones[0].departamentos.length()").value(8));
    }

    /**
     * Una región todavía cerrada se ofrece igual, deshabilitada y sin
     * departamentos: la lista las enseña todas para que abrirla sea cambiar un
     * dato. Si dejara de aparecer, habilitarla exigiría tocar la pantalla.
     */
    @Test
    void lasRegionesCerradasLleganDeshabilitadasYSinDepartamentos() throws Exception {
        mockMvc.perform(get("/api/v1/geo/territorio"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.regiones[1].clave").value("andina"))
                .andExpect(jsonPath("$.regiones[1].habilitada").value(false))
                .andExpect(jsonPath("$.regiones[1].departamentos.length()").value(0));
    }

    /** El árbol baja hasta el municipio: es lo que despliega el tercer nivel. */
    @Test
    void cadaDepartamentoDelCaribeTraeSusMunicipios() throws Exception {
        mockMvc.perform(get("/api/v1/geo/territorio"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.regiones[0].departamentos[0].codigoDane").exists())
                .andExpect(jsonPath("$.regiones[0].departamentos[0].municipios[0].nombre").exists());
    }

    /**
     * Sin sesión, con el mismo criterio que el catálogo de municipios: es
     * división oficial DANE y el registro público la necesita antes de existir
     * una sesión.
     */
    @Test
    void noExigeSesion() throws Exception {
        mockMvc.perform(get("/api/v1/geo/territorio")).andExpect(status().isOk());
    }
}
