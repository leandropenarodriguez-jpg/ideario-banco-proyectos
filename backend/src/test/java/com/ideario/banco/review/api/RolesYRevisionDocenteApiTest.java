package com.ideario.banco.review.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ideario.banco.support.IntegracionApiTest;
import com.ideario.banco.user.domain.RoleName;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

/**
 * Matriz de permisos para los tres roles: ESTUDIANTE, PROFESOR y ADMINISTRADOR.
 *
 * <p>Verifica el aislamiento entre estudiantes (RN-003), el seguimiento y la
 * revisión docente acotada a estudiantes asignados, la facultad del profesor de
 * cargar proyectos propios sin autorrevisarse y la reserva exclusiva de la
 * publicación en el repositorio público para el administrador.
 */
class RolesYRevisionDocenteApiTest extends IntegracionApiTest {

    private static final String PASSWORD = "Demo.Ideario2026";
    private static final String ADMIN = "adriana.castro@unimagdalena.edu.co";
    private static final String PROFESOR_A = "marta.villalba@unimagdalena.edu.co";
    private static final String PROFESOR_B = "rafael.zuleta@uniatlantico.edu.co";
    private static final String PROFESOR_PENDIENTE = "norelis.brito@uniguajira.edu.co";
    private static final String ESTUDIANTE_A = "laura.meza@unimagdalena.edu.co";
    private static final String ESTUDIANTE_B = "camilo.barros@uniatlantico.edu.co";

    @Autowired
    private ObjectMapper objectMapper;

    private long profesorAId;
    private long profesorBId;
    private long estudianteAId;
    private long estudianteBId;
    private long grupoId;

    @BeforeEach
    void prepararDatos() {
        datos.limpiar();
        datos.crearUsuario(ADMIN, "Adriana Castro", PASSWORD, RoleName.ADMINISTRADOR, true, "aprobada");
        profesorAId = datos.crearUsuario(
                PROFESOR_A, "Marta Villalba", PASSWORD, RoleName.PROFESOR, true, "aprobada");
        profesorBId = datos.crearUsuario(
                PROFESOR_B, "Rafael Zuleta", PASSWORD, RoleName.PROFESOR, true, "aprobada");
        datos.crearUsuario(
                PROFESOR_PENDIENTE, "Norelis Brito", PASSWORD, RoleName.PROFESOR, true, "pendiente");
        estudianteAId = datos.crearUsuario(
                ESTUDIANTE_A, "Laura Meza", PASSWORD, RoleName.ESTUDIANTE, true, "aprobada");
        estudianteBId = datos.crearUsuario(
                ESTUDIANTE_B, "Camilo Barros", PASSWORD, RoleName.ESTUDIANTE, true, "aprobada");
        grupoId = datos.crearGrupoAcademico(true);
    }

    @Test
    void elDirectorioDeTutoresSoloDevuelveProfesoresVigentesSinExponerCorreos() throws Exception {
        mockMvc.perform(get("/api/v1/tutores")
                        .header("Authorization", "Bearer " + acceso(ESTUDIANTE_A)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].nombre").value("Marta Villalba"))
                .andExpect(jsonPath("$[1].nombre").value("Rafael Zuleta"))
                .andExpect(jsonPath("$[0].correo").doesNotExist())
                .andExpect(jsonPath("$[0].email").doesNotExist());
    }

    @Test
    void elEstudianteCreaProyectoConTutorYQuedaAisladoDeOtrosEstudiantes() throws Exception {
        String creado = mockMvc.perform(post("/api/v1/proyectos")
                        .header("Authorization", "Bearer " + acceso(ESTUDIANTE_A))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grupoId\":" + grupoId + ",\"tutorId\":" + profesorAId + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tutorId").value(profesorAId))
                .andExpect(jsonPath("$.tutorNombre").value("Marta Villalba"))
                .andReturn().getResponse().getContentAsString();
        long proyectoId = objectMapper.readTree(creado).get("id").asLong();

        // Otro estudiante nunca puede ver proyectos privados de sus pares (RN-003 -> 404).
        String tokenEstudianteB = acceso(ESTUDIANTE_B);
        mockMvc.perform(get("/api/v1/proyectos/" + proyectoId)
                        .header("Authorization", "Bearer " + tokenEstudianteB))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/proyectos/" + proyectoId + "/observaciones")
                        .header("Authorization", "Bearer " + tokenEstudianteB))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/proyectos/" + proyectoId + "/historial")
                        .header("Authorization", "Bearer " + tokenEstudianteB))
                .andExpect(status().isNotFound());

        // El estudiante no accede a vistas docentes ni administrativas.
        mockMvc.perform(get("/api/v1/proyectos/tutorados")
                        .header("Authorization", "Bearer " + tokenEstudianteB))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/validacion/bandeja")
                        .header("Authorization", "Bearer " + tokenEstudianteB))
                .andExpect(status().isForbidden());
    }

    @Test
    void elProfesorVeTodosLosProyectosDeSusEstudiantesYAislaLosAjenos() throws Exception {
        long borradorA = datos.crearProyecto("PRY-2026-0101", "Borrador de Laura", estudianteAId, "borrador");
        long enviadoA = datos.crearProyecto("PRY-2026-0102", "Enviado de Laura", estudianteAId, "enviado", 6);
        long enviadoB = datos.crearProyecto("PRY-2026-0103", "Enviado de Camilo", estudianteBId, "enviado", 4);
        long propioProfesor = datos.crearProyecto("PRY-2026-0104", "Proyecto de Marta", profesorAId, "enviado", 3);

        asignarTutor(borradorA, profesorAId);
        asignarTutor(enviadoA, profesorAId);
        asignarTutor(enviadoB, profesorBId);

        String tokenProfesorA = acceso(PROFESOR_A);

        // /tutorados muestra borrador y enviado de sus estudiantes, jamás ajenos ni propios.
        mockMvc.perform(get("/api/v1/proyectos/tutorados")
                        .header("Authorization", "Bearer " + tokenProfesorA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2));

        // /bandeja del profesor solo contiene proyectos pendientes de sus estudiantes asignados.
        mockMvc.perform(get("/api/v1/validacion/bandeja")
                        .header("Authorization", "Bearer " + tokenProfesorA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(enviadoA));

        // Puede abrir el detalle del borrador de su estudiante y de su propio proyecto.
        mockMvc.perform(get("/api/v1/proyectos/" + borradorA)
                        .header("Authorization", "Bearer " + tokenProfesorA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.titulo").value("Borrador de Laura"));
        mockMvc.perform(get("/api/v1/proyectos/" + propioProfesor)
                        .header("Authorization", "Bearer " + tokenProfesorA))
                .andExpect(status().isOk());

        // Estudiante asignado a otro profesor responde 404 (RN-003), tanto al leer como al revisar.
        mockMvc.perform(get("/api/v1/proyectos/" + enviadoB)
                        .header("Authorization", "Bearer " + tokenProfesorA))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/proyectos/" + enviadoB + "/decision")
                        .header("Authorization", "Bearer " + tokenProfesorA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"aprobado\"}"))
                .andExpect(status().isNotFound());

        // El catálogo global sigue reservado al administrador.
        mockMvc.perform(get("/api/v1/proyectos")
                        .header("Authorization", "Bearer " + tokenProfesorA))
                .andExpect(status().isForbidden());
    }

    @Test
    void elProfesorCreaProyectoPropioPeroNoPuedeRevisarloNiPublicarEnElRepositorio() throws Exception {
        String tokenProfesorA = acceso(PROFESOR_A);

        // El profesor puede crear proyectos propios como autor.
        mockMvc.perform(post("/api/v1/proyectos")
                        .header("Authorization", "Bearer " + tokenProfesorA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grupoId\":" + grupoId + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("borrador"));

        // No puede asignarse a sí mismo como tutor.
        mockMvc.perform(post("/api/v1/proyectos")
                        .header("Authorization", "Bearer " + tokenProfesorA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grupoId\":" + grupoId + ",\"tutorId\":" + profesorAId + "}"))
                .andExpect(status().isUnprocessableEntity());

        // No puede tomar, observar ni decidir sobre su propio proyecto enviado (403).
        long propioEnviado = datos.crearProyecto("PRY-2026-0201", "Propio enviado", profesorAId, "enviado", 5);
        mockMvc.perform(post("/api/v1/proyectos/" + propioEnviado + "/revision")
                        .header("Authorization", "Bearer " + tokenProfesorA))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/proyectos/" + propioEnviado + "/decision")
                        .header("Authorization", "Bearer " + tokenProfesorA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"aprobado\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/proyectos/" + propioEnviado + "/observaciones")
                        .header("Authorization", "Bearer " + tokenProfesorA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contenido\":\"Autoobservación no permitida\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void elProfesorRevisaYApruebaProyectoDeSuEstudianteYElAdministradorLoPublica() throws Exception {
        long proyectoId = datos.crearProyecto(
                "PRY-2026-0301", "Intervención comunitaria", estudianteAId, "enviado", 5);
        asignarTutor(proyectoId, profesorAId);
        datos.otorgarConsentimiento(proyectoId, estudianteAId);

        String tokenProfesorA = acceso(PROFESOR_A);

        // El profesor tutor deja observación, toma para revisión y aprueba el proyecto.
        mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/observaciones")
                        .header("Authorization", "Bearer " + tokenProfesorA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contenido\":\"Buena estructura metodológica\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.autor").value("Marta Villalba"));

        mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/revision")
                        .header("Authorization", "Bearer " + tokenProfesorA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("en_revision"));

        mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/decision")
                        .header("Authorization", "Bearer " + tokenProfesorA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"aprobado\",\"observacion\":\"Aprobado en revisión docente\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("aprobado"));

        // El profesor NO puede publicar ni retirar del repositorio público (403).
        mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/publicacion")
                        .header("Authorization", "Bearer " + tokenProfesorA))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/proyectos/" + proyectoId + "/publicacion")
                        .header("Authorization", "Bearer " + tokenProfesorA))
                .andExpect(status().isForbidden());

        // El administrador conserva el control del repositorio y publica el proyecto aprobado.
        String tokenAdmin = acceso(ADMIN);
        mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/publicacion")
                        .header("Authorization", "Bearer " + tokenAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("publicado"));

        assertThat(jdbcTemplate.queryForObject(
                "SELECT status FROM projects WHERE id = ?", String.class, proyectoId))
                .isEqualTo("publicado");
    }

    private void asignarTutor(long proyectoId, long tutorId) {
        jdbcTemplate.update("UPDATE projects SET tutor_id = ? WHERE id = ?", tutorId, proyectoId);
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
