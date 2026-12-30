package com.ideario.banco.attachment.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ideario.banco.attachment.domain.AttachmentEntity;
import com.ideario.banco.project.service.ProyectoService;
import com.ideario.banco.support.AlmacenamientoEnMemoria;
import com.ideario.banco.support.IntegracionApiTest;
import com.ideario.banco.user.domain.RoleName;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

class AdjuntoApiTest extends IntegracionApiTest {

    private static final String PASSWORD = "Adm1n.Ideario2026";
    private static final String ADMIN = "adriana.castro@unimagdalena.edu.co";
    private static final String AUTOR = "laura.meza@unimagdalena.edu.co";
    private static final String OTRO_AUTOR = "diego.pertuz@unimagdalena.edu.co";

    private static final byte[] PDF = "%PDF-1.7\nprimer documento".getBytes(StandardCharsets.ISO_8859_1);

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProyectoService proyectoService;

    @Autowired
    private AlmacenamientoEnMemoria almacenamiento;

    private long autorId;
    private long adminId;
    private long grupoId;
    private long proyectoId;

    @BeforeEach
    void prepararDatos() {
        datos.limpiar();
        almacenamiento.vaciar();
        adminId = datos.crearUsuario(
                ADMIN, "Adriana Castro", PASSWORD, RoleName.ADMINISTRADOR, true, "aprobada");
        autorId = datos.crearUsuario(AUTOR, "Laura Meza", PASSWORD, RoleName.ESTUDIANTE, true, "aprobada");
        datos.crearUsuario(OTRO_AUTOR, "Diego Pertuz", PASSWORD, RoleName.ESTUDIANTE, true, "aprobada");
        grupoId = datos.crearGrupoAcademico(true);
        proyectoId = proyectoService.crearBorrador(autorId, grupoId).getId();
    }

    // ----- Subida -----------------------------------------------------------

    @Test
    void elDuenoSubeUnPdf() throws Exception {
        mockMvc.perform(multipart("/api/v1/proyectos/" + proyectoId + "/adjuntos")
                        .file(new MockMultipartFile("archivo", "informe.pdf", "application/pdf", PDF))
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("informe.pdf"))
                .andExpect(jsonPath("$.tipo").value("application/pdf"))
                .andExpect(jsonPath("$.publico").value(false));

        assertThat(almacenamiento.cuantosObjetos()).isOne();
    }

    /** La clave del objeto es aleatoria: el nombre del usuario no llega al almacén. */
    @Test
    void laClaveDelObjetoNoEsElNombreDelUsuario() throws Exception {
        subirPdf();

        String clave = jdbcTemplate.queryForObject(
                "SELECT stored_name FROM attachments WHERE project_id = ?", String.class, proyectoId);
        assertThat(clave)
                .doesNotContain("informe")
                .matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
    }

    /** El caso que motiva la verificación por bytes. */
    @Test
    void unEjecutableRenombradoAPdfSeRechaza() throws Exception {
        byte[] exe = {0x4D, 0x5A, (byte) 0x90, 0x00, 0x03, 0x00, 0x00, 0x00, 0x04, 0x00};

        mockMvc.perform(multipart("/api/v1/proyectos/" + proyectoId + "/adjuntos")
                        .file(new MockMultipartFile("archivo", "informe.pdf", "application/pdf", exe))
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isUnprocessableEntity());

        assertThat(almacenamiento.cuantosObjetos()).isZero();
        assertThat(contarAdjuntos()).isZero();
    }

    @Test
    void unZipDisfrazadoDeDocxSeRechaza() throws Exception {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(salida)) {
            zip.putNextEntry(new ZipEntry("payload.sh"));
            zip.write("rm -rf".getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }

        mockMvc.perform(multipart("/api/v1/proyectos/" + proyectoId + "/adjuntos")
                        .file(new MockMultipartFile("archivo", "tesis.docx",
                                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                salida.toByteArray()))
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isUnprocessableEntity());
    }

    /**
     * MockMvc no pasa por el analizador multipart del contenedor, así que esto
     * ejercita el tope del servicio. El tope del contenedor va configurado
     * aparte en `application.yml` para que la petición se corte antes de
     * cargarse entera en memoria.
     */
    @Test
    void unArchivoDeVeintiunMegasSeRechaza() throws Exception {
        byte[] enorme = new byte[(int) AttachmentEntity.TAMANO_MAXIMO_BYTES + 1024 * 1024];
        enorme[0] = 0x25;
        enorme[1] = 0x50;
        enorme[2] = 0x44;
        enorme[3] = 0x46;

        mockMvc.perform(multipart("/api/v1/proyectos/" + proyectoId + "/adjuntos")
                        .file(new MockMultipartFile("archivo", "enorme.pdf", "application/pdf", enorme))
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isUnprocessableEntity());

        assertThat(contarAdjuntos()).isZero();
    }

    @Test
    void unAutorNoAdjuntaAlProyectoDeOtro() throws Exception {
        mockMvc.perform(multipart("/api/v1/proyectos/" + proyectoId + "/adjuntos")
                        .file(new MockMultipartFile("archivo", "informe.pdf", "application/pdf", PDF))
                        .header("Authorization", "Bearer " + acceso(OTRO_AUTOR)))
                .andExpect(status().isNotFound());
    }

    @Test
    void unAdministradorCorrienteNoEditaAdjuntosDeUnProyectoAjeno() throws Exception {
        mockMvc.perform(multipart("/api/v1/proyectos/" + proyectoId + "/adjuntos")
                        .file(new MockMultipartFile("archivo", "informe.pdf", "application/pdf", PDF))
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isNotFound());

        long adjuntoId = subirPdf();
        mockMvc.perform(delete("/api/v1/adjuntos/" + adjuntoId)
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isNotFound());
    }

    @Test
    void unAdministradorCorrienteNoEditaAdjuntosDeUnProyectoPropioLegado() throws Exception {
        long proyectoLegado = datos.crearProyecto(
                "PRY-ADMIN-LEGADO", "Proyecto legado", adminId, "borrador");
        long adjuntoLegado = jdbcTemplate.queryForObject("""
                INSERT INTO attachments
                    (project_id, uploaded_by, original_name, stored_name,
                     content_type, size, is_public)
                VALUES (?, ?, 'legado.pdf', 'legado-admin.pdf',
                        'application/pdf', 1024, FALSE)
                RETURNING id
                """, Long.class, proyectoLegado, adminId);

        mockMvc.perform(multipart("/api/v1/proyectos/" + proyectoLegado + "/adjuntos")
                        .file(new MockMultipartFile("archivo", "nuevo.pdf", "application/pdf", PDF))
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/adjuntos/" + adjuntoLegado)
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isForbidden());
        assertThat(jdbcTemplate.queryForObject(
                "SELECT deleted_at IS NULL FROM attachments WHERE id = ?",
                Boolean.class, adjuntoLegado))
                .isTrue();
    }

    @Test
    void laSuspensionDeEnvioPermiteCorregirYLaTotalImpideMutarAdjuntos() throws Exception {
        long adjuntoId = subirPdf();
        String tokenAnteriorALaSuspension = acceso(AUTOR);
        jdbcTemplate.update("UPDATE users SET suspension = 'envio' WHERE id = ?", autorId);

        mockMvc.perform(get("/api/v1/proyectos/" + proyectoId + "/adjuntos")
                        .header("Authorization", "Bearer " + tokenAnteriorALaSuspension))
                .andExpect(status().isOk());
        mockMvc.perform(multipart("/api/v1/proyectos/" + proyectoId + "/adjuntos")
                        .file(new MockMultipartFile("archivo", "nuevo.pdf", "application/pdf", PDF))
                        .header("Authorization", "Bearer " + tokenAnteriorALaSuspension))
                .andExpect(status().isCreated());
        mockMvc.perform(delete("/api/v1/adjuntos/" + adjuntoId)
                        .header("Authorization", "Bearer " + tokenAnteriorALaSuspension))
                .andExpect(status().isNoContent());

        jdbcTemplate.update("UPDATE users SET suspension = 'total' WHERE id = ?", autorId);
        mockMvc.perform(multipart("/api/v1/proyectos/" + proyectoId + "/adjuntos")
                        .file(new MockMultipartFile("archivo", "bloqueado.pdf", "application/pdf", PDF))
                        .header("Authorization", "Bearer " + tokenAnteriorALaSuspension))
                .andExpect(status().isForbidden());
    }

    @Test
    void unAdministradorDeNivelSuperiorEditaLosAdjuntosDeSuPropioProyecto() throws Exception {
        jdbcTemplate.update("""
                UPDATE users
                SET superadmin = TRUE,
                    superadmin_granted_by = id,
                    superadmin_granted_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """, adminId);
        long proyectoPropio = proyectoService.crearBorrador(adminId, grupoId).getId();

        String cuerpo = mockMvc.perform(multipart(
                        "/api/v1/proyectos/" + proyectoPropio + "/adjuntos")
                        .file(new MockMultipartFile("archivo", "propio.pdf", "application/pdf", PDF))
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long adjuntoId = objectMapper.readTree(cuerpo).get("id").asLong();

        mockMvc.perform(delete("/api/v1/adjuntos/" + adjuntoId)
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isNoContent());
        assertThat(jdbcTemplate.queryForObject(
                "SELECT deleted_by FROM attachments WHERE id = ?", Long.class, adjuntoId))
                .isEqualTo(adminId);
    }

    @Test
    void noSeAdjuntaAUnProyectoYaEnviado() throws Exception {
        jdbcTemplate.update("UPDATE projects SET status = 'enviado' WHERE id = ?", proyectoId);

        mockMvc.perform(multipart("/api/v1/proyectos/" + proyectoId + "/adjuntos")
                        .file(new MockMultipartFile("archivo", "informe.pdf", "application/pdf", PDF))
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isConflict());
    }

    // ----- Listado y descarga -----------------------------------------------

    @Test
    void elDuenoYElAdministradorListan() throws Exception {
        subirPdf();

        mockMvc.perform(get("/api/v1/proyectos/" + proyectoId + "/adjuntos")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        mockMvc.perform(get("/api/v1/proyectos/" + proyectoId + "/adjuntos")
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void unTerceroNoListaLosAdjuntos() throws Exception {
        subirPdf();

        mockMvc.perform(get("/api/v1/proyectos/" + proyectoId + "/adjuntos")
                        .header("Authorization", "Bearer " + acceso(OTRO_AUTOR)))
                .andExpect(status().isNotFound());
    }

    /** Nunca `inline`: un archivo subido no se interpreta en el origen de Ideario. */
    @Test
    void laDescargaVaSiempreComoAdjunto() throws Exception {
        long adjuntoId = subirPdf();

        byte[] descargado = mockMvc.perform(
                        get("/api/v1/adjuntos/" + adjuntoId + "/contenido")
                                .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition",
                        org.hamcrest.Matchers.startsWith("attachment")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andReturn().getResponse().getContentAsByteArray();

        assertThat(descargado).isEqualTo(PDF);
    }

    @Test
    void unAutorNoDescargaElAdjuntoDeOtro() throws Exception {
        long adjuntoId = subirPdf();

        mockMvc.perform(get("/api/v1/adjuntos/" + adjuntoId + "/contenido")
                        .header("Authorization", "Bearer " + acceso(OTRO_AUTOR)))
                .andExpect(status().isNotFound());
    }

    @Test
    void elAdministradorSiDescarga() throws Exception {
        long adjuntoId = subirPdf();

        mockMvc.perform(get("/api/v1/adjuntos/" + adjuntoId + "/contenido")
                        .header("Authorization", "Bearer " + acceso(ADMIN)))
                .andExpect(status().isOk());
    }

    @Test
    void unRolAdministradorRetiradoNoDaAccesoALosAdjuntosAjenos() throws Exception {
        long adjuntoId = subirPdf();
        String tokenEmitidoComoAdministrador = acceso(ADMIN);
        jdbcTemplate.update("DELETE FROM user_roles WHERE user_id = ?", adminId);
        jdbcTemplate.update("""
                INSERT INTO user_roles (user_id, role_id)
                SELECT ?, id FROM roles WHERE name = 'ESTUDIANTE'
                """, adminId);

        mockMvc.perform(get("/api/v1/proyectos/" + proyectoId + "/adjuntos")
                        .header("Authorization", "Bearer " + tokenEmitidoComoAdministrador))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/adjuntos/" + adjuntoId + "/contenido")
                        .header("Authorization", "Bearer " + tokenEmitidoComoAdministrador))
                .andExpect(status().isNotFound());
    }

    @Test
    void sinTokenNoSeDescarga() throws Exception {
        long adjuntoId = subirPdf();

        mockMvc.perform(get("/api/v1/adjuntos/" + adjuntoId + "/contenido"))
                .andExpect(status().isUnauthorized());
    }

    // ----- Visibilidad -----------------------------------------------------

    @Test
    void elDuenoMarcaPublicoUnAdjuntoEditable() throws Exception {
        long adjuntoId = subirPdf();

        mockMvc.perform(patch("/api/v1/adjuntos/" + adjuntoId + "/visibilidad")
                        .header("Authorization", "Bearer " + acceso(AUTOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"publico\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(String.valueOf(adjuntoId)))
                .andExpect(jsonPath("$.publico").value(true));

        assertThat(jdbcTemplate.queryForObject(
                "SELECT is_public FROM attachments WHERE id = ?", Boolean.class, adjuntoId))
                .isTrue();
    }

    @Test
    void unAnonimoNoCambiaLaVisibilidadDelAdjunto() throws Exception {
        long adjuntoId = subirPdf();

        mockMvc.perform(patch("/api/v1/adjuntos/" + adjuntoId + "/visibilidad")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"publico\":true}"))
                .andExpect(status().isUnauthorized());

        assertThat(jdbcTemplate.queryForObject(
                "SELECT is_public FROM attachments WHERE id = ?", Boolean.class, adjuntoId))
                .isFalse();
    }

    @Test
    void volverPrivadoRetiraElAdjuntoDelRepositorioPublico() throws Exception {
        long adjuntoId = subirPdf();

        cambiarVisibilidad(adjuntoId, true)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publico").value(true));
        cambiarVisibilidad(adjuntoId, false)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publico").value(false));

        assertThat(jdbcTemplate.queryForObject(
                "SELECT is_public FROM attachments WHERE id = ?", Boolean.class, adjuntoId))
                .isFalse();

        String codigo = jdbcTemplate.queryForObject(
                "SELECT code FROM projects WHERE id = ?", String.class, proyectoId);
        jdbcTemplate.update("UPDATE projects SET status = 'publicado' WHERE id = ?", proyectoId);
        datos.otorgarConsentimiento(proyectoId, autorId);

        mockMvc.perform(get("/api/v1/publico/proyectos/" + codigo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.adjuntos.length()").value(0));
        mockMvc.perform(get("/api/v1/publico/adjuntos/" + adjuntoId + "/contenido"))
                .andExpect(status().isNotFound());
    }

    @Test
    void unTerceroNoCambiaLaVisibilidadDelAdjunto() throws Exception {
        long adjuntoId = subirPdf();

        mockMvc.perform(patch("/api/v1/adjuntos/" + adjuntoId + "/visibilidad")
                        .header("Authorization", "Bearer " + acceso(OTRO_AUTOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"publico\":true}"))
                .andExpect(status().isNotFound());

        assertThat(jdbcTemplate.queryForObject(
                "SELECT is_public FROM attachments WHERE id = ?", Boolean.class, adjuntoId))
                .isFalse();
    }

    @Test
    void noSeCambiaLaVisibilidadDespuesDelEnvio() throws Exception {
        long adjuntoId = subirPdf();
        jdbcTemplate.update("UPDATE projects SET status = 'enviado' WHERE id = ?", proyectoId);

        mockMvc.perform(patch("/api/v1/adjuntos/" + adjuntoId + "/visibilidad")
                        .header("Authorization", "Bearer " + acceso(AUTOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"publico\":true}"))
                .andExpect(status().isConflict());

        assertThat(jdbcTemplate.queryForObject(
                "SELECT is_public FROM attachments WHERE id = ?", Boolean.class, adjuntoId))
                .isFalse();
    }

    @Test
    void unAdjuntoEliminadoNoCambiaSuVisibilidad() throws Exception {
        long adjuntoId = subirPdf();
        mockMvc.perform(delete("/api/v1/adjuntos/" + adjuntoId)
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isNoContent());

        mockMvc.perform(patch("/api/v1/adjuntos/" + adjuntoId + "/visibilidad")
                        .header("Authorization", "Bearer " + acceso(AUTOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"publico\":true}"))
                .andExpect(status().isNotFound());

        assertThat(jdbcTemplate.queryForObject(
                "SELECT is_public FROM attachments WHERE id = ?", Boolean.class, adjuntoId))
                .isFalse();
    }

    // ----- Borrado ----------------------------------------------------------

    @Test
    void elBorradoEsLogicoYConservaLaFilaYElObjeto() throws Exception {
        long adjuntoId = subirPdf();

        mockMvc.perform(delete("/api/v1/adjuntos/" + adjuntoId)
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isNoContent());

        assertThat(contarAdjuntos()).isOne();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT deleted_by FROM attachments WHERE id = ?", Long.class, adjuntoId))
                .isEqualTo(autorId);
        assertThat(almacenamiento.cuantosObjetos()).isOne();

        mockMvc.perform(get("/api/v1/adjuntos/" + adjuntoId + "/contenido")
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isNotFound());
    }

    @Test
    void unTerceroNoBorraElAdjunto() throws Exception {
        long adjuntoId = subirPdf();

        mockMvc.perform(delete("/api/v1/adjuntos/" + adjuntoId)
                        .header("Authorization", "Bearer " + acceso(OTRO_AUTOR)))
                .andExpect(status().isNotFound());
    }

    @Test
    void noSeBorraUnAdjuntoDespuesDelEnvio() throws Exception {
        long adjuntoId = subirPdf();
        jdbcTemplate.update("UPDATE projects SET status = 'enviado' WHERE id = ?", proyectoId);

        mockMvc.perform(delete("/api/v1/adjuntos/" + adjuntoId)
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isConflict());
        assertThat(jdbcTemplate.queryForObject(
                "SELECT deleted_at IS NULL FROM attachments WHERE id = ?", Boolean.class, adjuntoId))
                .isTrue();
    }

    // ----- Utilidades -------------------------------------------------------

    private long subirPdf() throws Exception {
        String cuerpo = mockMvc.perform(multipart("/api/v1/proyectos/" + proyectoId + "/adjuntos")
                        .file(new MockMultipartFile("archivo", "informe.pdf", "application/pdf", PDF))
                        .header("Authorization", "Bearer " + acceso(AUTOR)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(cuerpo).get("id").asLong();
    }

    private ResultActions cambiarVisibilidad(long adjuntoId, boolean publico) throws Exception {
        return mockMvc.perform(patch("/api/v1/adjuntos/" + adjuntoId + "/visibilidad")
                .header("Authorization", "Bearer " + acceso(AUTOR))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"publico\":" + publico + "}"));
    }

    private int contarAdjuntos() {
        Integer total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM attachments WHERE project_id = ?", Integer.class, proyectoId);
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
