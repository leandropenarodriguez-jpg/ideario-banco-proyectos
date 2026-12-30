package com.ideario.banco.project.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ideario.banco.project.domain.PasoDeBorrador;
import com.ideario.banco.project.service.ProyectoService;
import com.ideario.banco.support.IntegracionApiTest;
import com.ideario.banco.user.domain.RoleName;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

/**
 * El paso donde se quedó el autor vive en el servidor y pertenece a su cuenta.
 *
 * <p>Lo que se comprueba aquí no es que el campo viaje —eso lo diría cualquier
 * prueba de serialización—, sino las dos cosas por las que se guarda en base y
 * no en el navegador: que sobrevive a cerrar sesión y que ninguna cuenta puede
 * leer ni mover el marcador de otra.
 */
class PasoDelBorradorApiTest extends IntegracionApiTest {

    private static final String PASSWORD = "Adm1n.Ideario2026";
    private static final String AUTOR = "laura.meza@unimagdalena.edu.co";
    private static final String OTRO_AUTOR = "diego.pertuz@unimagdalena.edu.co";

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProyectoService proyectoService;

    private long autorId;
    private long otroAutorId;
    private long grupoId;

    @BeforeEach
    void prepararDatos() {
        datos.limpiar();
        autorId = datos.crearUsuario(
                AUTOR, "Laura Meza", PASSWORD, RoleName.ESTUDIANTE, true, "aprobada");
        otroAutorId = datos.crearUsuario(
                OTRO_AUTOR, "Diego Pertuz", PASSWORD, RoleName.PROFESOR, true, "aprobada");
        grupoId = datos.crearGrupoAcademico(true);
    }

    @Test
    void elBorradorNaceEnElPrimerPaso() throws Exception {
        long proyectoId = crearBorrador(autorId);

        mockMvc.perform(get("/api/v1/proyectos/" + proyectoId)
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pasoGuardado").value("identificacion"));
    }

    /**
     * La razón de ser de todo esto: el marcador no está en la sesión. Se guarda
     * con un token, se pide con otro emitido después, y tiene que seguir ahí.
     */
    @Test
    void elPasoGuardadoSobreviveACerrarSesion() throws Exception {
        long proyectoId = crearBorrador(autorId);
        guardar(proyectoId, acceso(AUTOR), "\"pasoGuardado\":\"documentos\"");

        String sesionNueva = acceso(AUTOR);
        mockMvc.perform(get("/api/v1/proyectos/" + proyectoId)
                        .header("Authorization", "Bearer " + sesionNueva))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pasoGuardado").value("documentos"));

        mockMvc.perform(get("/api/v1/proyectos/mios")
                        .param("bandeja", "borradores")
                        .header("Authorization", "Bearer " + sesionNueva))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].paso.clave").value("documentos"))
                // Contra el enum y no contra un 4 escrito a mano: el «paso N de
                // M» sale de la posición de la constante, y clavar el número
                // aquí sólo obliga a reescribir la prueba cada vez que el
                // formulario gana un paso, sin comprobar nada más.
                .andExpect(jsonPath("$.content[0].paso.numero")
                        .value(PasoDeBorrador.DOCUMENTOS.numero()))
                .andExpect(jsonPath("$.content[0].paso.total").value(PasoDeBorrador.total()));
    }

    /**
     * Cada cuenta lleva el suyo. Dos borradores en el mismo paso de partida, cada
     * autor mueve el propio, y ninguno de los dos ve moverse el del otro.
     */
    @Test
    void cadaCuentaLlevaSuPropioMarcador() throws Exception {
        long mio = crearBorrador(autorId);
        long suyo = crearBorrador(otroAutorId);

        guardar(mio, acceso(AUTOR), "\"pasoGuardado\":\"ubicacion\"");
        guardar(suyo, acceso(OTRO_AUTOR), "\"pasoGuardado\":\"envio\"");

        assertThat(pasoEnBase(mio)).isEqualTo("ubicacion");
        assertThat(pasoEnBase(suyo)).isEqualTo("envio");
    }

    /**
     * IDOR: el proyecto ajeno responde 404 —no 403, que confirmaría que existe—
     * y, sobre todo, no se le mueve el marcador.
     */
    @Test
    void nadiePuedeMoverElMarcadorDeOtraCuenta() throws Exception {
        long ajeno = crearBorrador(otroAutorId);

        mockMvc.perform(put("/api/v1/proyectos/" + ajeno)
                        .header("Authorization", "Bearer " + acceso(AUTOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pasoGuardado\":\"envio\",\"actualizadoEl\":\""
                                + version(ajeno, acceso(OTRO_AUTOR)) + "\"}"))
                .andExpect(status().isNotFound());

        assertThat(pasoEnBase(ajeno)).isEqualTo("identificacion");
    }

    /** Ni leerlo: la bandeja de una cuenta no contiene nada de la otra. */
    @Test
    void laBandejaNoEnsenaElPasoDeOtraCuenta() throws Exception {
        crearBorrador(otroAutorId);

        mockMvc.perform(get("/api/v1/proyectos/mios")
                        .param("bandeja", "borradores")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0));
    }

    /**
     * Omitir el campo es «no lo muevas». Sin esto, cualquier cliente que no
     * conozca el paso —un script, una integración, una versión vieja de la
     * aplicación— le rebobinaría el borrador al autor en cada guardado.
     */
    @Test
    void guardarSinMandarElPasoNoLoRebobina() throws Exception {
        long proyectoId = crearBorrador(autorId);
        String token = acceso(AUTOR);
        guardar(proyectoId, token, "\"pasoGuardado\":\"formulacion\"");

        guardar(proyectoId, token, "\"titulo\":\"Sin tocar el paso\"");

        assertThat(pasoEnBase(proyectoId)).isEqualTo("formulacion");
        mockMvc.perform(get("/api/v1/proyectos/" + proyectoId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.titulo").value("Sin tocar el paso"))
                .andExpect(jsonPath("$.pasoGuardado").value("formulacion"));
    }

    /**
     * Un paso inventado es una petición mal formada, y el rechazo es completo:
     * la transacción no deja a medias el título con el paso sin escribir.
     */
    @Test
    void unPasoInventadoEs400YNoEscribeNada() throws Exception {
        long proyectoId = crearBorrador(autorId);
        String token = acceso(AUTOR);

        mockMvc.perform(put("/api/v1/proyectos/" + proyectoId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"titulo\":\"No debería guardarse\","
                                + "\"pasoGuardado\":\"resumen\","
                                + "\"actualizadoEl\":\"" + version(proyectoId, token) + "\"}"))
                .andExpect(status().isBadRequest());

        assertThat(pasoEnBase(proyectoId)).isEqualTo("identificacion");
        mockMvc.perform(get("/api/v1/proyectos/" + proyectoId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.titulo").doesNotExist());
    }

    /**
     * Un proyecto que ya salió de las manos del autor no admite mover el paso,
     * por la misma regla que no admite editar la ficha (RN-004). El marcador no
     * es una puerta trasera para escribir en un proyecto en revisión.
     */
    @Test
    void unProyectoFueraDelAutorNoAdmiteMoverElPaso() throws Exception {
        long enviado = datos.crearProyecto("PRY-2026-7001", "Ya enviado", autorId, "enviado");
        String token = acceso(AUTOR);

        mockMvc.perform(put("/api/v1/proyectos/" + enviado)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pasoGuardado\":\"envio\",\"actualizadoEl\":\""
                                + version(enviado, token) + "\"}"))
                .andExpect(status().isConflict());

        assertThat(pasoEnBase(enviado)).isEqualTo("identificacion");
    }

    /** La bandeja manda la última escritura: es con lo que se elige qué borrador se retoma. */
    @Test
    void laBandejaDiceCuandoSeGuardoPorUltimaVez() throws Exception {
        long proyectoId = crearBorrador(autorId);
        String token = acceso(AUTOR);
        guardar(proyectoId, token, "\"pasoGuardado\":\"ubicacion\"");

        mockMvc.perform(get("/api/v1/proyectos/mios")
                        .param("bandeja", "borradores")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].actualizadoEl").isNotEmpty());
    }

    private long crearBorrador(long propietarioId) {
        return proyectoService.crearBorrador(propietarioId, grupoId).getId();
    }

    private void guardar(long proyectoId, String token, String campo) throws Exception {
        mockMvc.perform(put("/api/v1/proyectos/" + proyectoId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{" + campo + ",\"actualizadoEl\":\""
                                + version(proyectoId, token) + "\"}"))
                .andExpect(status().isOk());
    }

    private String version(long proyectoId, String token) throws Exception {
        String cuerpo = mockMvc.perform(get("/api/v1/proyectos/" + proyectoId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(cuerpo).get("actualizadoEl").asText();
    }

    /**
     * Se comprueba contra la columna y no contra la respuesta: lo que se afirma
     * es que quedó escrito, y un endpoint que devolviera lo que acaba de recibir
     * pasaría la prueba sin haber guardado nada.
     */
    private String pasoEnBase(long proyectoId) {
        return jdbcTemplate.queryForObject(
                "SELECT draft_step FROM projects WHERE id = ?", String.class, proyectoId);
    }

    private String acceso(String correo) throws Exception {
        String cuerpo = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + correo + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(cuerpo).get("accessToken").asText();
    }
}
