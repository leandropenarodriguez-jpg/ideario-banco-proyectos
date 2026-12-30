package com.ideario.banco.notification.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ideario.banco.support.IntegracionApiTest;
import com.ideario.banco.user.domain.RoleName;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

/**
 * Las notificaciones se generan como efecto de las transiciones que ya existen,
 * dentro de su misma transacción.
 */
class GeneracionDeNotificacionesTest extends IntegracionApiTest {

    private static final String PASSWORD = "Adm1n.Ideario2026";
    private static final String ADMIN = "adriana.castro@unimagdalena.edu.co";
    private static final String AUTOR = "laura.meza@unimagdalena.edu.co";

    @Autowired
    private ObjectMapper objectMapper;

    private long adminId;
    private long autorId;

    @BeforeEach
    void prepararDatos() {
        datos.limpiar();
        adminId = datos.crearUsuario(
                ADMIN, "Adriana Castro", PASSWORD, RoleName.ADMINISTRADOR, true, "aprobada");
        autorId = datos.crearUsuario(
                AUTOR, "Laura Meza", PASSWORD, RoleName.ESTUDIANTE, true, "aprobada");
    }

    // ----- Al nivel superior -------------------------------------------------

    @Test
    void aprobarAvisaAlNivelSuperiorPorqueTodaviaSePuedeRevertir() throws Exception {
        long superiorId = crearNivelSuperior();
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Correcto", autorId, "enviado");

        decidir(proyectoId, "{\"decision\":\"aprobado\"}").andExpect(status().isOk());

        assertThat(avisos(superiorId, "decision_reversible")).isOne();
    }

    @Test
    void rechazarTambienAvisa() throws Exception {
        long superiorId = crearNivelSuperior();
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Fuera", autorId, "enviado");

        decidir(proyectoId, "{\"decision\":\"rechazado\",\"observacion\":\"No procede\"}")
                .andExpect(status().isOk());

        assertThat(avisos(superiorId, "decision_reversible")).isOne();
    }

    @Test
    void devolverNoAvisaAlNivelSuperiorPorqueNoHayNadaQueRevertir() throws Exception {
        // Devolver no es una decisión firme: la pelota vuelve al autor y el
        // estado no admite reversión. Avisar aquí seria ruido.
        long superiorId = crearNivelSuperior();
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "A corregir", autorId, "enviado");

        decidir(proyectoId, "{\"decision\":\"devuelto\",\"observacion\":\"Falta metodología\"}")
                .andExpect(status().isOk());

        assertThat(avisos(superiorId, "decision_reversible")).isZero();
    }

    @Test
    void quienDecideNoSeAvisaASiMismo() throws Exception {
        // El administrador que decide es aquí el propio nivel superior. Recibir
        // una notificación de tu propia acción es ruido, y el ruido es lo que
        // hace que se dejen de leer las que si importan.
        marcarNivelSuperior(adminId);
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Correcto", autorId, "enviado");

        decidir(proyectoId, "{\"decision\":\"aprobado\"}").andExpect(status().isOk());

        assertThat(avisos(adminId, "decision_reversible")).isZero();
    }

    // ----- Al autor ----------------------------------------------------------

    @Test
    void devolverAvisaAlAutorDeLaDecisionYDeLaObservacion() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "A corregir", autorId, "enviado");

        decidir(proyectoId, "{\"decision\":\"devuelto\",\"observacion\":\"Falta metodología\"}")
                .andExpect(status().isOk());

        assertThat(avisos(autorId, "proyecto_devuelto")).isOne();
        assertThat(avisos(autorId, "observacion_nueva")).isOne();
    }

    @Test
    void aprobarYPublicarAvisanAlAutor() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Correcto", autorId, "enviado");
        datos.otorgarConsentimiento(proyectoId, autorId);

        decidir(proyectoId, "{\"decision\":\"aprobado\"}").andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/publicacion")
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isOk());

        assertThat(avisos(autorId, "proyecto_aprobado")).isOne();
        assertThat(avisos(autorId, "proyecto_publicado")).isOne();
    }

    @Test
    void unaObservacionSinDecidirAvisaAlAutor() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "En estudio", autorId, "en_revision");

        mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/observaciones")
                        .header("Authorization", "Bearer " + acceso(ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contenido\":\"Revisa las referencias\"}"))
                .andExpect(status().isCreated());

        assertThat(avisos(autorId, "observacion_nueva")).isOne();
    }

    // ----- Al administrador --------------------------------------------------

    @Test
    void enviarUnProyectoAvisaAlAdministradorYNoAlAutor() throws Exception {
        long proyectoId = crearYCompletarBorrador();

        mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/envio")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isOk());

        assertThat(avisos(adminId, "proyecto_en_bandeja")).isOne();
        assertThat(avisos(autorId, "proyecto_en_bandeja")).isZero();
    }

    @Test
    void unaCuentaDeProfesorPendienteAvisaAlAdministrador() throws Exception {
        registrar("Hernán Maestre", "hernan.maestre@unicesar.edu.co", "PROFESOR");

        assertThat(avisos(adminId, "cuenta_por_aprobar")).isOne();
    }

    @Test
    void unEstudianteQueSeRegistraNoGeneraAvisoDeAprobacion() throws Exception {
        registrar("Nuevo Estudiante", "nuevo.estudiante@unimagdalena.edu.co", "ESTUDIANTE");

        // Un estudiante nace aprobado: no hay nada que resolver.
        assertThat(avisos(adminId, "cuenta_por_aprobar")).isZero();
    }

    // ----- Atomicidad --------------------------------------------------------

    @Test
    void unaDecisionFallidaNoDejaNotificacionHuerfana() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Borrador", autorId, "borrador");

        decidir(proyectoId, "{\"decision\":\"aprobado\"}").andExpect(status().isConflict());

        assertThat(contar("SELECT COUNT(*) FROM user_notifications WHERE project_id = ?",
                proyectoId)).isZero();
    }

    @Test
    void unaDevolucionSinObservacionNoDejaNotificacionHuerfana() throws Exception {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Sin explicar", autorId, "enviado");

        decidir(proyectoId, "{\"decision\":\"devuelto\"}").andExpect(status().isUnprocessableEntity());

        assertThat(contar("SELECT COUNT(*) FROM user_notifications WHERE project_id = ?",
                proyectoId)).isZero();
    }

    // ----- Utilidades --------------------------------------------------------

    private void registrar(String nombre, String correo, String rol) throws Exception {
        Long municipioId = jdbcTemplate.queryForObject(
                "SELECT id FROM municipalities WHERE dane_code = '47001'", Long.class);
        mockMvc.perform(post("/api/v1/auth/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"%s","email":"%s","password":"Demo.Ideario2026",
                                 "rol":"%s","institucion":"Universidad","programa":"Ingeniería",
                                 "municipioId":"%s","aceptaTerminos":true,
                                 "autorizaTratamiento":true}
                                """.formatted(nombre, correo, rol, municipioId)))
                .andExpect(status().isCreated());
    }

    private long crearYCompletarBorrador() throws Exception {
        long grupoId = datos.crearGrupoAcademico(true);
        String cuerpo = mockMvc.perform(post("/api/v1/proyectos")
                        .header("Authorization", "Bearer " + acceso(AUTOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grupoId\":\"" + grupoId + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long proyectoId = objectMapper.readTree(cuerpo).get("id").asLong();

        // Se completa por SQL: lo que se prueba es el aviso del envío, no la
        // validación de la ficha, que tiene sus propias pruebas.
        jdbcTemplate.update("""
                UPDATE projects SET title = 'Listo para enviar',
                       category_id = (SELECT id FROM categories WHERE slug = 'ing'),
                       project_type_id = (SELECT id FROM project_types WHERE name = 'investigación'),
                       municipality_id = (SELECT id FROM municipalities WHERE dane_code = '47001'),
                       summary = 'Resumen', problem_statement = 'Problema',
                       general_objective = 'Objetivo',
                       specific_objectives = ARRAY['Uno'], methodology = 'Método',
                       keywords = ARRAY['clave'], year = 2026
                 WHERE id = ?
                """, proyectoId);
        jdbcTemplate.update("""
                INSERT INTO project_authors (project_id, user_id, author_name, is_principal,
                                             created_at, updated_at)
                SELECT ?, ?, full_name, TRUE, now(), now() FROM users WHERE id = ?
                 ON CONFLICT DO NOTHING
                """, proyectoId, autorId, autorId);
        jdbcTemplate.update("""
                INSERT INTO attachments (project_id, uploaded_by, original_name, stored_name,
                                         content_type, size, is_public, created_at, updated_at)
                VALUES (?, ?, 'principal.pdf', ?, 'application/pdf', 1024, FALSE, now(), now())
                """, proyectoId, autorId, java.util.UUID.randomUUID().toString());
        jdbcTemplate.update("""
                INSERT INTO publication_consents (project_id, accepted_by, accepted,
                                                  consent_version, created_at, updated_at)
                VALUES (?, ?, TRUE, 'tratamiento-datos-v1', now(), now())
                """, proyectoId, autorId);
        Long declaracionId = jdbcTemplate.queryForObject("""
                INSERT INTO project_sdg_declarations (project_id, version, declared_by)
                VALUES (?, 1, ?) RETURNING id
                """, Long.class, proyectoId, autorId);
        jdbcTemplate.update("""
                INSERT INTO project_sdg_contributions
                    (declaration_id, sdg_number, contribution,
                     primary_contribution, automated)
                VALUES (?, 4, 'Aporta a oportunidades educativas verificables.', TRUE, FALSE)
                """, declaracionId);
        return proyectoId;
    }

    private org.springframework.test.web.servlet.ResultActions decidir(long id, String cuerpo)
            throws Exception {
        return mockMvc.perform(post("/api/v1/proyectos/" + id + "/decision")
                .header("Authorization", "Bearer " + acceso(ADMIN))
                .contentType(MediaType.APPLICATION_JSON)
                .content(cuerpo));
    }

    private long crearNivelSuperior() {
        long id = datos.crearUsuario(
                "super.uno@ideario.co", "Super Uno", PASSWORD,
                RoleName.ADMINISTRADOR, true, "aprobada");
        marcarNivelSuperior(id);
        return id;
    }

    /** Con SQL porque no existe ningún camino en el código para concederla. */
    private void marcarNivelSuperior(long usuarioId) {
        jdbcTemplate.update("""
                UPDATE users SET superadmin = TRUE, superadmin_granted_by = ?,
                                 superadmin_granted_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """, usuarioId, usuarioId);
    }

    private int avisos(long destinatarioId, String tipo) {
        return contar("SELECT COUNT(*) FROM user_notifications "
                + "WHERE recipient_id = ? AND type = ?", destinatarioId, tipo);
    }

    private int contar(String consulta, Object... argumentos) {
        Integer total = jdbcTemplate.queryForObject(consulta, Integer.class, argumentos);
        return total == null ? 0 : total;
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
