package com.ideario.banco.project.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ideario.banco.project.domain.ProjectStatus;
import com.ideario.banco.project.service.ProyectoService;
import com.ideario.banco.support.IntegracionApiTest;
import com.ideario.banco.user.domain.RoleName;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

/**
 * El cupo de borradores protege el espacio privado del autor y es independiente
 * del límite de propuestas que ya esperan decisión.
 */
class LimiteDeBorradoresApiTest extends IntegracionApiTest {

    private static final String PASSWORD = "Adm1n.Ideario2026";
    private static final String AUTOR = "laura.meza@unimagdalena.edu.co";
    private static final String OTRO_AUTOR = "diego.pertuz@unimagdalena.edu.co";
    private static final String ADMIN = "administrador@ideario.test";

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProyectoService proyectoService;

    private long autorId;
    private long otroAutorId;
    private long adminId;
    private long grupoId;

    @BeforeEach
    void prepararDatos() {
        datos.limpiar();
        autorId = datos.crearUsuario(
                AUTOR, "Laura Meza", PASSWORD, RoleName.ESTUDIANTE, true, "aprobada");
        otroAutorId = datos.crearUsuario(
                OTRO_AUTOR, "Diego Pertuz", PASSWORD, RoleName.PROFESOR, true, "aprobada");
        adminId = datos.crearUsuario(
                ADMIN, "Administrador", PASSWORD, RoleName.ADMINISTRADOR, true, "aprobada");
        grupoId = datos.crearGrupoAcademico(true);
    }

    @Test
    void elCupoCuentaSoloBorradoresDelAutor() throws Exception {
        proyectoService.crearBorrador(autorId, grupoId);
        proyectoService.crearBorrador(autorId, grupoId);
        long noBorrador = proyectoService.crearBorrador(autorId, grupoId).getId();
        jdbcTemplate.update("UPDATE projects SET status = 'enviado' WHERE id = ?", noBorrador);
        for (int indice = 0; indice < 30; indice++) {
            proyectoService.crearBorrador(otroAutorId, grupoId);
        }

        esperarCupo(acceso(AUTOR), 2, 30);
        esperarCupo(acceso(OTRO_AUTOR), 30, 30);
    }

    @Test
    void elTrigesimoSeCreaYElTrigesimoPrimeroNoDejaRastro() throws Exception {
        for (int indice = 0; indice < 30; indice++) {
            proyectoService.crearBorrador(autorId, grupoId);
        }
        esperarCupo(acceso(AUTOR), 30, 30);

        mockMvc.perform(post("/api/v1/proyectos")
                        .header("Authorization", "Bearer " + acceso(AUTOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grupoId\":\"" + grupoId + "\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message")
                        .value(org.hamcrest.Matchers.containsString("máximo de 30")));

        assertThat(contar("SELECT COUNT(*) FROM projects WHERE owner_id = ?", autorId))
                .isEqualTo(30);
        assertThat(contar("SELECT COUNT(*) FROM project_authors WHERE user_id = ?", autorId))
                .isEqualTo(30);
        assertThat(contar("""
                SELECT COUNT(*)
                  FROM project_status_history historial
                  JOIN projects proyecto ON proyecto.id = historial.project_id
                 WHERE proyecto.owner_id = ?
                """, autorId)).isEqualTo(30);
    }

    @Test
    void enviarUnBorradorLiberaCupoParaOtro() throws Exception {
        String token = acceso(AUTOR);
        long listo = prepararEnviable(token);
        for (int indice = 1; indice < 30; indice++) {
            proyectoService.crearBorrador(autorId, grupoId);
        }
        esperarCupo(token, 30, 30);

        mockMvc.perform(post("/api/v1/proyectos/" + listo + "/envio")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("enviado"));
        esperarCupo(token, 29, 30);

        mockMvc.perform(post("/api/v1/proyectos")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grupoId\":\"" + grupoId + "\"}"))
                .andExpect(status().isCreated());
        esperarCupo(token, 30, 30);
    }

    /** No hay ruta HTTP de archivado; aquí se fija la semántica del contador. */
    @Test
    void archivarUnBorradorPorElFlujoAdministrativoLiberaCupo() throws Exception {
        long primero = 0;
        for (int indice = 0; indice < 30; indice++) {
            long id = proyectoService.crearBorrador(autorId, grupoId).getId();
            if (indice == 0) {
                primero = id;
            }
        }
        String token = acceso(AUTOR);
        esperarCupo(token, 30, 30);

        proyectoService.aplicarDecision(primero, adminId, ProjectStatus.ARCHIVADO);
        esperarCupo(token, 29, 30);

        mockMvc.perform(post("/api/v1/proyectos")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grupoId\":\"" + grupoId + "\"}"))
                .andExpect(status().isCreated());
        esperarCupo(token, 30, 30);
    }

    @Test
    void dosAltasConcurrentesEnElBordeNoSuperanTreinta() throws Exception {
        for (int indice = 0; indice < 29; indice++) {
            proyectoService.crearBorrador(autorId, grupoId);
        }
        String token = acceso(AUTOR);
        CountDownLatch preparados = new CountDownLatch(2);
        CountDownLatch salida = new CountDownLatch(1);
        List<Callable<Integer>> altas = new ArrayList<>();
        for (int indice = 0; indice < 2; indice++) {
            altas.add(() -> {
                preparados.countDown();
                salida.await();
                return mockMvc.perform(post("/api/v1/proyectos")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"grupoId\":\"" + grupoId + "\"}"))
                        .andReturn().getResponse().getStatus();
            });
        }

        ExecutorService hilos = Executors.newFixedThreadPool(2);
        List<Integer> estados = new ArrayList<>();
        try {
            List<Future<Integer>> resultados = altas.stream().map(hilos::submit).toList();
            preparados.await();
            salida.countDown();
            for (Future<Integer> resultado : resultados) {
                estados.add(resultado.get());
            }
        } finally {
            hilos.shutdownNow();
        }

        assertThat(estados).containsExactlyInAnyOrder(201, 422);
        assertThat(contar("SELECT COUNT(*) FROM projects WHERE owner_id = ?", autorId))
                .isEqualTo(30);
        assertThat(contar("SELECT COUNT(*) FROM project_authors WHERE user_id = ?", autorId))
                .isEqualTo(30);
        assertThat(contar("""
                SELECT COUNT(*)
                  FROM project_status_history historial
                  JOIN projects proyecto ON proyecto.id = historial.project_id
                 WHERE proyecto.owner_id = ?
                """, autorId)).isEqualTo(30);
    }

    @Test
    void losTopesDeTreintaBorradoresYTresPendientesSonIndependientes() throws Exception {
        for (int indice = 0; indice < 3; indice++) {
            long pendiente = proyectoService.crearBorrador(autorId, grupoId).getId();
            jdbcTemplate.update("UPDATE projects SET status = 'enviado' WHERE id = ?", pendiente);
        }
        String token = acceso(AUTOR);
        long listo = prepararEnviable(token);
        for (int indice = 1; indice < 30; indice++) {
            proyectoService.crearBorrador(autorId, grupoId);
        }

        esperarCupo(token, 30, 30);
        mockMvc.perform(post("/api/v1/proyectos")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"grupoId\":\"" + grupoId + "\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message")
                        .value(org.hamcrest.Matchers.containsString("máximo de 30")));

        mockMvc.perform(post("/api/v1/proyectos/" + listo + "/envio")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message")
                        .value(org.hamcrest.Matchers.containsString("máximo de 3")));

        assertThat(estadoDe(listo)).isEqualTo("borrador");
        assertThat(contar("""
                SELECT COUNT(*) FROM projects
                 WHERE owner_id = ? AND status IN ('enviado', 'en_revision')
                """, autorId)).isEqualTo(3);
        esperarCupo(token, 30, 30);
    }

    private long prepararEnviable(String token) throws Exception {
        long id = proyectoService.crearBorrador(autorId, grupoId).getId();
        Long categoriaId = jdbcTemplate.queryForObject(
                "SELECT id FROM categories WHERE slug = 'ing'", Long.class);
        Long tipoId = jdbcTemplate.queryForObject(
                "SELECT id FROM project_types ORDER BY id LIMIT 1", Long.class);

        mockMvc.perform(put("/api/v1/proyectos/" + id)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"titulo":"Propuesta lista para enviar",
                                 "categoriaId":"%d","tipoId":"%d",
                                 "resumen":"Resumen suficiente para la ficha mínima.",
                                 "planteamientoProblema":"El problema está descrito aquí.",
                                 "objetivoGeneral":"Caracterizar la situación.",
                                 "objetivosEspecificos":["Levantar información primaria"],
                                 "metodologia":"Muestreo por estaciones fijas.",
                                 "palabrasClave":["agua"],"autorizaPublicacion":true,
                                 "actualizadoEl":"%s"}
                                """.formatted(categoriaId, tipoId, versionDe(id, token))))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/v1/proyectos/" + id + "/ods")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"versionEsperada":null,"contribuciones":[
                                  {"numeroOds":9,"principal":true,
                                   "contribucion":"Desarrolla una solución aplicable al territorio."}
                                ]}
                                """))
                .andExpect(status().isOk());

        Instant ahora = Instant.now();
        jdbcTemplate.update("""
                INSERT INTO attachments (project_id, uploaded_by, original_name, stored_name,
                                         content_type, size, is_public, created_at, updated_at)
                VALUES (?, ?, 'documento-principal.pdf', ?, 'application/pdf', 2048,
                        FALSE, ?, ?)
                """, id, autorId, UUID.randomUUID().toString(),
                Timestamp.from(ahora), Timestamp.from(ahora));
        return id;
    }

    private String versionDe(long proyectoId, String token) throws Exception {
        String cuerpo = mockMvc.perform(get("/api/v1/proyectos/" + proyectoId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(cuerpo).get("actualizadoEl").asText();
    }

    private void esperarCupo(String token, int borradores, int maximo) throws Exception {
        mockMvc.perform(get("/api/v1/proyectos/mios/cupo")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.borradores").value(borradores))
                .andExpect(jsonPath("$.maximo").value(maximo));
    }

    private int contar(String consulta, Object... argumentos) {
        Integer total = jdbcTemplate.queryForObject(consulta, Integer.class, argumentos);
        return total == null ? 0 : total;
    }

    private String estadoDe(long proyectoId) {
        return jdbcTemplate.queryForObject(
                "SELECT status FROM projects WHERE id = ?", String.class, proyectoId);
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
