package com.ideario.banco.project.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ideario.banco.project.service.ProyectoService;
import com.ideario.banco.support.IntegracionApiTest;
import com.ideario.banco.user.domain.RoleName;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

/**
 * Los lugares donde se aplica un proyecto (modelo multi-localización de MGA).
 *
 * <p>La tabla y la entidad existían desde la Fase 1 de MGA, pero <strong>ningún
 * DTO las exponía</strong>: solo las escribía el sembrador. Estas pruebas fijan
 * el contrato que las abre, y en particular las tres reglas que se rompen sin
 * hacer ruido — el punto opcional, la lista ausente que no borra, y el municipio
 * inventado que sin comprobación llegaría a la clave foránea y saldría como 500.
 */
class UbicacionesDeProyectoApiTest extends IntegracionApiTest {

    private static final String PASSWORD = "Adm1n.Ideario2026";
    private static final String AUTOR = "laura.meza@unimagdalena.edu.co";

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProyectoService proyectoService;

    private long autorId;
    private long grupoId;
    private long santaMarta;
    private long barranquilla;

    @BeforeEach
    void prepararDatos() {
        datos.limpiar();
        autorId = datos.crearUsuario(
                AUTOR, "Laura Meza", PASSWORD, RoleName.ESTUDIANTE, true, "aprobada");
        grupoId = datos.crearGrupoAcademico(true);
        santaMarta = idDeMunicipio("47001");
        barranquilla = idDeMunicipio("08001");
    }

    @Test
    void guardaLasUbicacionesConSuPuntoYLasDevuelve() throws Exception {
        long proyectoId = crearBorrador();

        guardar(proyectoId, """
                "ubicaciones":[
                  {"municipioId":"%d","centroPoblado":"Bonda","poblacionAfectada":true,
                   "latitud":11.234343,"longitud":-74.124786}
                ]""".formatted(santaMarta))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ubicaciones.length()").value(1))
                .andExpect(jsonPath("$.ubicaciones[0].centroPoblado").value("Bonda"))
                .andExpect(jsonPath("$.ubicaciones[0].poblacionAfectada").value(true))
                .andExpect(jsonPath("$.ubicaciones[0].latitud").value(11.234343))
                .andExpect(jsonPath("$.ubicaciones[0].longitud").value(-74.124786));

        assertThat(coordenadaEnBase(proyectoId)).isEqualTo(new BigDecimal("11.234343"));
    }

    /**
     * El punto es opcional: una ubicación sin situar es válida y la lectura
     * territorial le pone el centroide de su municipio. Es el caso de todo lo
     * registrado antes de que el campo existiera.
     */
    @Test
    void admiteUnaUbicacionSinPunto() throws Exception {
        long proyectoId = crearBorrador();

        guardar(proyectoId, """
                "ubicaciones":[{"municipioId":"%d","centroPoblado":"Taganga"}]"""
                .formatted(santaMarta))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ubicaciones[0].latitud").doesNotExist())
                .andExpect(jsonPath("$.ubicaciones[0].longitud").doesNotExist());

        assertThat(coordenadaEnBase(proyectoId)).isNull();
    }

    /** Media coordenada no sitúa nada, y la base lo rechazaría con un 500. */
    @Test
    void rechazaMediaCoordenada() throws Exception {
        long proyectoId = crearBorrador();

        guardar(proyectoId, """
                "ubicaciones":[{"municipioId":"%d","latitud":11.2}]""".formatted(santaMarta))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rechazaUnaLatitudFueraDeRango() throws Exception {
        long proyectoId = crearBorrador();

        guardar(proyectoId, """
                "ubicaciones":[{"municipioId":"%d","latitud":91,"longitud":-74}]"""
                .formatted(santaMarta))
                .andExpect(status().isBadRequest());
    }

    /**
     * El error más frecuente al copiar coordenadas: pegar el par al revés. Con
     * la latitud y la longitud cambiadas de sitio, la latitud pasa a valer −74,
     * que está dentro del rango legal de una latitud y fuera de Colombia por
     * completo. El rango de ±90 no lo caza; la caja del país sí, y el punto no
     * acaba en mitad del océano Índico.
     */
    @Test
    void rechazaElParDeCoordenadasInvertido() throws Exception {
        long proyectoId = crearBorrador();

        guardar(proyectoId, """
                "ubicaciones":[{"municipioId":"%d","latitud":-74.199,"longitud":11.2408}]"""
                .formatted(santaMarta))
                .andExpect(status().isBadRequest());
    }

    /** No se confía en que el navegador haya validado: quien llama con curl no pasa por él. */
    @Test
    void rechazaUnPuntoDeOtroPais() throws Exception {
        long proyectoId = crearBorrador();

        guardar(proyectoId, """
                "ubicaciones":[{"municipioId":"%d","latitud":40.4168,"longitud":-3.7038}]"""
                .formatted(santaMarta))
                .andExpect(status().isBadRequest());
    }

    /** San Andrés está lejísimos del continente y es Colombia: la caja lo incluye. */
    @Test
    void admiteUnPuntoDelArchipielago() throws Exception {
        long proyectoId = crearBorrador();

        guardar(proyectoId, """
                "ubicaciones":[{"municipioId":"%d","latitud":12.5847,"longitud":-81.7006}]"""
                .formatted(santaMarta))
                .andExpect(status().isOk());
    }

    /**
     * Un municipio inventado tiene que salir como regla de negocio y nombrado.
     * Sin la comprobación llega a `fk_project_locations_municipality` y el autor
     * ve «error del servidor» por un dato suyo que puede corregir.
     */
    @Test
    void rechazaUnMunicipioQueNoExiste() throws Exception {
        long proyectoId = crearBorrador();

        guardar(proyectoId, """
                "ubicaciones":[{"municipioId":"999999"}]""")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value(
                        org.hamcrest.Matchers.containsString("999999")));
    }

    /**
     * Omitir la clave no es declarar «ninguna». Un cliente que no conozca el
     * campo —un script, otra app— guardaría el título y dejaría al proyecto sin
     * cobertura territorial sin haberlo pedido.
     */
    @Test
    void omitirLasUbicacionesNoBorraLasQueYaEstaban() throws Exception {
        long proyectoId = crearBorrador();
        guardar(proyectoId, """
                "ubicaciones":[{"municipioId":"%d","centroPoblado":"Bonda"}]"""
                .formatted(santaMarta))
                .andExpect(status().isOk());

        guardar(proyectoId, "\"titulo\":\"Otro título\"")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ubicaciones.length()").value(1))
                .andExpect(jsonPath("$.ubicaciones[0].centroPoblado").value("Bonda"));
    }

    /** La lista vacía sí es una declaración y deja el proyecto sin lugares. */
    @Test
    void laListaVaciaQuitaLasUbicaciones() throws Exception {
        long proyectoId = crearBorrador();
        guardar(proyectoId, """
                "ubicaciones":[{"municipioId":"%d"}]""".formatted(santaMarta))
                .andExpect(status().isOk());

        guardar(proyectoId, "\"ubicaciones\":[]")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ubicaciones.length()").value(0));
    }

    /**
     * Dos filas del mismo par proyecto-municipio violan el índice único de la
     * V26. Se queda la primera en vez de reventar: el autor no tiene forma de
     * entender un error de restricción.
     */
    @Test
    void unMunicipioRepetidoSeGuardaUnaSolaVez() throws Exception {
        long proyectoId = crearBorrador();

        guardar(proyectoId, """
                "ubicaciones":[
                  {"municipioId":"%d","centroPoblado":"Bonda"},
                  {"municipioId":"%d","centroPoblado":"Minca"}
                ]""".formatted(santaMarta, santaMarta))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ubicaciones.length()").value(1))
                .andExpect(jsonPath("$.ubicaciones[0].centroPoblado").value("Bonda"));
    }

    /**
     * El flujo real de «Punto en el mapa»: se declara el municipio sin punto y,
     * segundos después, un segundo guardado le añade la coordenada exacta. Las
     * dos veces es el MISMO municipio, así que la segunda tiene que actualizar
     * la fila y no crear otra — con un `clear()` más `add()` ciego, Hibernate
     * manda el INSERT antes que el DELETE del `orphanRemoval` y el índice único
     * de la V26 revienta con un 500 en el segundo guardado, no en el primero.
     */
    @Test
    void situarUnaUbicacionQueYaExistiaActualizaLaFilaEnVezDeDuplicarla() throws Exception {
        long proyectoId = crearBorrador();
        guardar(proyectoId, """
                "ubicaciones":[{"municipioId":"%d","centroPoblado":"Bonda"}]"""
                .formatted(santaMarta))
                .andExpect(status().isOk());

        guardar(proyectoId, """
                "ubicaciones":[
                  {"municipioId":"%d","centroPoblado":"Bonda",
                   "latitud":11.234343,"longitud":-74.124786}
                ]""".formatted(santaMarta))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ubicaciones.length()").value(1))
                .andExpect(jsonPath("$.ubicaciones[0].latitud").value(11.234343));

        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM project_locations WHERE project_id = ?",
                Integer.class, proyectoId)).isEqualTo(1);
        assertThat(coordenadaEnBase(proyectoId)).isEqualTo(new BigDecimal("11.234343"));
    }

    @Test
    void reemplazaElConjuntoEnteroYNoLoAcumula() throws Exception {
        long proyectoId = crearBorrador();
        guardar(proyectoId, """
                "ubicaciones":[{"municipioId":"%d"}]""".formatted(santaMarta))
                .andExpect(status().isOk());

        guardar(proyectoId, """
                "ubicaciones":[{"municipioId":"%d","centroPoblado":"Juan Mina"}]"""
                .formatted(barranquilla))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ubicaciones.length()").value(1))
                .andExpect(jsonPath("$.ubicaciones[0].municipioId")
                        .value(String.valueOf(barranquilla)));
    }

    /** RN-004: un proyecto que salió de las manos del autor no se edita. */
    @Test
    void unProyectoEnviadoNoAdmiteCambiarSusUbicaciones() throws Exception {
        long proyectoId = crearBorrador();
        String version = versionDe(proyectoId);
        jdbcTemplate.update("UPDATE projects SET status = 'enviado' WHERE id = ?", proyectoId);

        mockMvc.perform(put("/api/v1/proyectos/" + proyectoId)
                        .header("Authorization", "Bearer " + acceso(AUTOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"actualizadoEl\":\"" + version + "\","
                                + "\"ubicaciones\":[{\"municipioId\":\"" + santaMarta + "\"}]}"))
                .andExpect(status().isConflict());
    }

    // ----- Apoyo --------------------------------------------------------------

    private org.springframework.test.web.servlet.ResultActions guardar(
            long proyectoId, String camposJson) throws Exception {
        return mockMvc.perform(put("/api/v1/proyectos/" + proyectoId)
                .header("Authorization", "Bearer " + acceso(AUTOR))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"actualizadoEl\":\"" + versionDe(proyectoId) + "\"," + camposJson + "}"));
    }

    private BigDecimal coordenadaEnBase(long proyectoId) {
        return jdbcTemplate.queryForObject(
                "SELECT latitude FROM project_locations WHERE project_id = ?",
                BigDecimal.class, proyectoId);
    }

    private long idDeMunicipio(String codigoDane) {
        return jdbcTemplate.queryForObject(
                "SELECT id FROM municipalities WHERE dane_code = ?", Long.class, codigoDane);
    }

    private long crearBorrador() {
        return proyectoService.crearBorrador(autorId, grupoId).getId();
    }

    private String versionDe(long proyectoId) throws Exception {
        return objectMapper.readTree(mockMvc.perform(
                        get("/api/v1/proyectos/" + proyectoId)
                                .header("Authorization", "Bearer " + acceso(AUTOR)))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString())
                .get("actualizadoEl").asText();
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
