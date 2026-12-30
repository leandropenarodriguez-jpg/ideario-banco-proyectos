package com.ideario.banco.auth.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ideario.banco.support.IntegracionApiTest;
import com.ideario.banco.user.domain.RoleName;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class RegistroApiTest extends IntegracionApiTest {

    private static final String PASSWORD_VALIDA = "Ideario.2026.Segura";

    private long municipioId;

    @BeforeEach
    void prepararDatos() {
        datos.limpiar();
        municipioId = jdbcTemplate.queryForObject(
                "SELECT id FROM municipalities WHERE dane_code = '47001'", Long.class);
    }

    // ----- Alta ---------------------------------------------------------------

    @Test
    void unEstudianteQuedaAprobadoYPuedeEntrarDeInmediato() throws Exception {
        mockMvc.perform(registro("nueva.estudiante@unimagdalena.edu.co", "ESTUDIANTE"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estadoCuenta").value("aprobada"))
                .andExpect(jsonPath("$.requiereAprobacion").value(false));

        mockMvc.perform(login("nueva.estudiante@unimagdalena.edu.co"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());
    }

    /**
     * RF-002: el profesor espera aprobación. El login debe fallar con el mismo
     * 401 genérico que cualquier otro motivo, para no revelar el estado.
     */
    @Test
    void unProfesorQuedaPendienteYNoPuedeEntrar() throws Exception {
        mockMvc.perform(registro("nuevo.profesor@unimagdalena.edu.co", "PROFESOR"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estadoCuenta").value("pendiente"))
                .andExpect(jsonPath("$.requiereAprobacion").value(true));

        String cuerpo = mockMvc.perform(login("nuevo.profesor@unimagdalena.edu.co"))
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();

        String cuerpoInexistente = mockMvc.perform(login("no.existe@unimagdalena.edu.co"))
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();

        assertThat(mensajeDe(cuerpo)).isEqualTo(mensajeDe(cuerpoInexistente));
    }

    /** RN-002: ADMINISTRADOR no es un valor expresable en el DTO. */
    @Test
    void noSePuedeRegistrarUnAdministrador() throws Exception {
        mockMvc.perform(registro("aspirante.admin@unimagdalena.edu.co", "ADMINISTRADOR"))
                .andExpect(status().isBadRequest());

        Integer creados = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM users WHERE email = ?", Integer.class,
                "aspirante.admin@unimagdalena.edu.co");
        assertThat(creados).isZero();
    }

    @Test
    void unCorreoDuplicadoDevuelveConflicto() throws Exception {
        mockMvc.perform(registro("repetida@unimagdalena.edu.co", "ESTUDIANTE"))
                .andExpect(status().isCreated());

        mockMvc.perform(registro("repetida@unimagdalena.edu.co", "ESTUDIANTE"))
                .andExpect(status().isConflict());
    }

    /** Da igual la caja del correo: el mismo buzón no se registra dos veces. */
    @Test
    void elCorreoDuplicadoNoDistingueMayusculas() throws Exception {
        mockMvc.perform(registro("Ana.Rivera@unimagdalena.edu.co", "ESTUDIANTE"))
                .andExpect(status().isCreated());

        mockMvc.perform(registro("ana.rivera@unimagdalena.edu.co", "ESTUDIANTE"))
                .andExpect(status().isConflict());
    }

    // ----- Consentimiento (Ley 1581) -----------------------------------------

    @Test
    void elConsentimientoQuedaPersistidoConSuVersion() throws Exception {
        mockMvc.perform(registro("con.consentimiento@unimagdalena.edu.co", "ESTUDIANTE"))
                .andExpect(status().isCreated());

        List<Map<String, Object>> consentimientos = jdbcTemplate.queryForList("""
                SELECT c.type, c.accepted, c.consent_version, c.accepted_at
                FROM user_consents c JOIN users u ON u.id = c.user_id
                WHERE u.email = ?
                ORDER BY c.type
                """, "con.consentimiento@unimagdalena.edu.co");

        assertThat(consentimientos).hasSize(2);
        assertThat(consentimientos).allSatisfy(fila -> {
            assertThat(fila.get("accepted")).isEqualTo(true);
            assertThat((String) fila.get("consent_version")).isNotBlank();
            assertThat(fila.get("accepted_at")).isNotNull();
        });
        assertThat(consentimientos.get(0).get("type")).isEqualTo("terminos");
        assertThat(consentimientos.get(1).get("type")).isEqualTo("tratamiento_datos");
    }

    @Test
    void sinAceptarElTratamientoNoHayAlta() throws Exception {
        mockMvc.perform(post("/api/v1/auth/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoDeRegistro(
                                "sin.consentimiento@unimagdalena.edu.co", "ESTUDIANTE",
                                PASSWORD_VALIDA, true, false)))
                .andExpect(status().isBadRequest());

        Integer creados = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM users", Integer.class);
        assertThat(creados).isZero();
    }

    // ----- Contraseña y perfil ------------------------------------------------

    @Test
    void unaContrasenaDebilSeRechazaEnElServidor() throws Exception {
        mockMvc.perform(post("/api/v1/auth/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoDeRegistro(
                                "debil@unimagdalena.edu.co", "ESTUDIANTE", "corta1", true, true)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.length()").value(1));
    }

    @Test
    void elAltaCreaElPerfilAcademico() throws Exception {
        mockMvc.perform(registro("con.perfil@unimagdalena.edu.co", "ESTUDIANTE"))
                .andExpect(status().isCreated());

        Map<String, Object> perfil = jdbcTemplate.queryForMap("""
                SELECT p.institution, p.academic_program, p.municipality_id
                FROM profiles p JOIN users u ON u.id = p.user_id
                WHERE u.email = ?
                """, "con.perfil@unimagdalena.edu.co");

        assertThat(perfil.get("institution")).isEqualTo("Universidad del Magdalena");
        assertThat(perfil.get("academic_program")).isEqualTo("Ingeniería Ambiental");
        assertThat(perfil.get("municipality_id")).isEqualTo(municipioId);
    }

    @Test
    void elAltaPersisteJuntosLaIdentidadElPerfilElRolYLosConsentimientos() throws Exception {
        String correo = "registro.completo@unimagdalena.edu.co";
        mockMvc.perform(post("/api/v1/auth/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Laura Meza","email":"%s",
                                 "password":"%s","rol":"PROFESOR",
                                 "institucion":"Universidad del Magdalena",
                                 "programa":"Ingeniería Ambiental","municipioId":"%d",
                                 "aceptaTerminos":true,"autorizaTratamiento":true}
                                """.formatted(correo, PASSWORD_VALIDA, municipioId)))
                .andExpect(status().isCreated());

        Map<String, Object> alta = jdbcTemplate.queryForMap("""
                SELECT u.full_name, u.email, r.name AS role_name,
                       p.institution, p.academic_program, p.municipality_id
                FROM users u
                JOIN user_roles ur ON ur.user_id = u.id
                JOIN roles r ON r.id = ur.role_id
                JOIN profiles p ON p.user_id = u.id
                WHERE u.email = ?
                """, correo);

        assertThat(alta).containsEntry("full_name", "Laura Meza")
                .containsEntry("email", correo)
                .containsEntry("role_name", RoleName.PROFESOR.name())
                .containsEntry("institution", "Universidad del Magdalena")
                .containsEntry("academic_program", "Ingeniería Ambiental")
                .containsEntry("municipality_id", municipioId);

        List<Map<String, Object>> consentimientos = jdbcTemplate.queryForList("""
                SELECT c.type, c.accepted, c.consent_version, c.accepted_at
                FROM user_consents c JOIN users u ON u.id = c.user_id
                WHERE u.email = ? ORDER BY c.type
                """, correo);
        assertThat(consentimientos).hasSize(2).allSatisfy(consentimiento -> {
            assertThat(consentimiento.get("accepted")).isEqualTo(true);
            assertThat((String) consentimiento.get("consent_version")).isNotBlank();
            assertThat(consentimiento.get("accepted_at")).isNotNull();
        });
        assertThat(consentimientos).extracting(fila -> fila.get("type"))
                .containsExactly("terminos", "tratamiento_datos");
    }

    @Test
    void elAltaAsignaElRolPedido() throws Exception {
        mockMvc.perform(registro("con.rol@unimagdalena.edu.co", "PROFESOR"))
                .andExpect(status().isCreated());

        String rol = jdbcTemplate.queryForObject("""
                SELECT r.name FROM roles r
                JOIN user_roles ur ON ur.role_id = r.id
                JOIN users u ON u.id = ur.user_id
                WHERE u.email = ?
                """, String.class, "con.rol@unimagdalena.edu.co");
        assertThat(rol).isEqualTo(RoleName.PROFESOR.name());
    }

    /** El alta no autentica: no devuelve token ni hash. */
    @Test
    void laRespuestaNoLlevaTokenNiHash() throws Exception {
        String cuerpo = mockMvc.perform(registro("sin.token@unimagdalena.edu.co", "ESTUDIANTE"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken").doesNotExist())
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andReturn().getResponse().getContentAsString();

        assertThat(cuerpo).doesNotContain("$2a$").doesNotContain("password");
    }

    /**
     * El registro es público y pide municipio: si su catálogo exigiera sesión, el
     * formulario no se podría completar. Se abre solo la lectura.
     */
    @Test
    void elCatalogoDeMunicipiosSeLeeSinSesion() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/api/v1/geo/municipios?size=5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()")
                        .value(org.hamcrest.Matchers.greaterThan(0)));
    }

    @Test
    void elCatalogoDeDocentesSeLeeSinSesionSinExponerCorreos() throws Exception {
        datos.crearUsuario(
                "marta.docente@unimagdalena.edu.co", "Marta Villalba", PASSWORD_VALIDA,
                RoleName.PROFESOR, true, "aprobada");
        datos.crearUsuario(
                "pendiente.docente@unimagdalena.edu.co", "Docente Pendiente", PASSWORD_VALIDA,
                RoleName.PROFESOR, true, "pendiente");

        String cuerpo = mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/api/v1/tutores"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].nombre").value("Marta Villalba"))
                .andReturn().getResponse().getContentAsString();

        assertThat(cuerpo).doesNotContain("marta.docente@unimagdalena.edu.co");
    }

    @Test
    void elEstudianteRegistraSuDocenteACargoYRechazaUnoNoValido() throws Exception {
        long profesorId = datos.crearUsuario(
                "docente.registro@unimagdalena.edu.co", "Rafael Zuleta", PASSWORD_VALIDA,
                RoleName.PROFESOR, true, "aprobada");
        long otroEstudianteId = datos.crearUsuario(
                "par.estudiante@unimagdalena.edu.co", "Otro Estudiante", PASSWORD_VALIDA,
                RoleName.ESTUDIANTE, true, "aprobada");

        mockMvc.perform(post("/api/v1/auth/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Estudiante Con Tutor","email":"con.tutor@unimagdalena.edu.co",
                                 "password":"%s","rol":"ESTUDIANTE",
                                 "institucion":"Universidad del Magdalena",
                                 "programa":"Ingeniería de Sistemas","municipioId":"%d",
                                 "aceptaTerminos":true,"autorizaTratamiento":true,
                                 "tutorId":%d}
                                """.formatted(PASSWORD_VALIDA, municipioId, profesorId)))
                .andExpect(status().isCreated());

        Long tutorGuardado = jdbcTemplate.queryForObject("""
                SELECT p.tutor_id FROM profiles p
                JOIN users u ON u.id = p.user_id
                WHERE u.email = ?
                """, Long.class, "con.tutor@unimagdalena.edu.co");
        assertThat(tutorGuardado).isEqualTo(profesorId);

        mockMvc.perform(post("/api/v1/auth/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Estudiante Mal Tutor","email":"mal.tutor@unimagdalena.edu.co",
                                 "password":"%s","rol":"ESTUDIANTE",
                                 "institucion":"Universidad del Magdalena",
                                 "programa":"Ingeniería de Sistemas","municipioId":"%d",
                                 "aceptaTerminos":true,"autorizaTratamiento":true,
                                 "tutorId":%d}
                                """.formatted(PASSWORD_VALIDA, municipioId, otroEstudianteId)))
                .andExpect(status().isUnprocessableEntity());
    }

    /** Abrir la lectura no abre nada más: el resto de la API sigue cerrado. */
    @Test
    void abrirMunicipiosNoAbreElRestoDeLaApi() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/api/v1/catalogos/categorias"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/api/v1/proyectos/mios"))
                .andExpect(status().isUnauthorized());
    }

    // ----- Utilidades ---------------------------------------------------------

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder registro(
            String correo, String rol) {
        return post("/api/v1/auth/registro")
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpoDeRegistro(correo, rol, PASSWORD_VALIDA, true, true));
    }

    private String cuerpoDeRegistro(
            String correo, String rol, String password, boolean terminos, boolean tratamiento) {
        return """
                {"nombre":"Persona de Prueba","email":"%s","password":"%s","rol":"%s",
                 "institucion":"Universidad del Magdalena","programa":"Ingeniería Ambiental",
                 "municipioId":"%d","aceptaTerminos":%b,"autorizaTratamiento":%b}
                """.formatted(correo, password, rol, municipioId, terminos, tratamiento);
    }

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder login(
            String correo) {
        return post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + correo + "\",\"password\":\"" + PASSWORD_VALIDA + "\"}");
    }

    private static String mensajeDe(String cuerpo) {
        int inicio = cuerpo.indexOf("\"message\"");
        return inicio < 0 ? cuerpo : cuerpo.substring(inicio, Math.min(inicio + 80, cuerpo.length()));
    }
}
