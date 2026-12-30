package com.ideario.banco.attachment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ideario.banco.project.service.ProyectoService;
import com.ideario.banco.shared.error.StateConflictException;
import com.ideario.banco.support.IntegracionApiTest;
import com.ideario.banco.user.domain.RoleName;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

class ConcurrenciaAdjuntoTest extends IntegracionApiTest {

    @Autowired
    private AdjuntoService adjuntoService;

    @Autowired
    private ProyectoService proyectoService;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private long autorId;
    private long proyectoId;
    private long adjuntoId;

    @BeforeEach
    void preparar() {
        datos.limpiar();
        autorId = datos.crearUsuario(
                "concurrencia.adjunto@ideario.edu.co", "Autora Concurrente", "Clave.Segura1",
                RoleName.ESTUDIANTE, true, "aprobada");
        proyectoId = datos.crearProyecto(
                "PRY-ADJ-CARRERA", "Proyecto concurrente", autorId, "borrador");
        jdbcTemplate.update("""
                UPDATE projects
                SET summary = 'Resumen suficiente',
                    problem_statement = 'Problema verificable',
                    general_objective = 'Objetivo general',
                    specific_objectives = ARRAY['Objetivo específico'],
                    methodology = 'Metodología verificable',
                    keywords = ARRAY['concurrencia']
                WHERE id = ?
                """, proyectoId);
        adjuntoId = jdbcTemplate.queryForObject("""
                INSERT INTO attachments
                    (project_id, uploaded_by, original_name, stored_name,
                     content_type, size, is_public)
                VALUES (?, ?, 'principal.pdf', 'adjunto-concurrencia.pdf',
                        'application/pdf', 1024, FALSE)
                RETURNING id
                """, Long.class, proyectoId, autorId);
        datos.otorgarConsentimiento(proyectoId, autorId);
    }

    @Test
    @Timeout(20)
    void enviarYEliminarAdjuntoSerializanSobreLaFilaDelProyecto() throws Exception {
        ExecutorService ejecutor = Executors.newFixedThreadPool(2);
        CountDownLatch envioAplicado = new CountDownLatch(1);
        CountDownLatch liberarEnvio = new CountDownLatch(1);

        try {
            Future<?> envio = ejecutor.submit(() -> new TransactionTemplate(transactionManager)
                    .executeWithoutResult(estado -> {
                        proyectoService.enviar(proyectoId, autorId);
                        envioAplicado.countDown();
                        esperar(liberarEnvio);
                    }));
            assertThat(envioAplicado.await(5, TimeUnit.SECONDS)).isTrue();

            CountDownLatch borradoIniciado = new CountDownLatch(1);
            Future<Throwable> borrado = ejecutor.submit(() -> {
                borradoIniciado.countDown();
                try {
                    adjuntoService.eliminar(adjuntoId, autorId);
                    return null;
                } catch (Throwable fallo) {
                    return fallo;
                }
            });
            assertThat(borradoIniciado.await(5, TimeUnit.SECONDS)).isTrue();

            assertThatThrownBy(() -> borrado.get(1, TimeUnit.SECONDS))
                    .isInstanceOf(TimeoutException.class);
            liberarEnvio.countDown();
            envio.get(5, TimeUnit.SECONDS);

            assertThat(borrado.get(5, TimeUnit.SECONDS))
                    .isInstanceOf(StateConflictException.class);
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT status FROM projects WHERE id = ?", String.class, proyectoId))
                    .isEqualTo("enviado");
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT deleted_at IS NULL FROM attachments WHERE id = ?",
                    Boolean.class, adjuntoId))
                    .isTrue();
        } finally {
            liberarEnvio.countDown();
            ejecutor.shutdownNow();
        }
    }

    @Test
    @Timeout(20)
    void enviarYCambiarVisibilidadSerializanSobreLaFilaDelProyecto() throws Exception {
        ExecutorService ejecutor = Executors.newFixedThreadPool(2);
        CountDownLatch envioAplicado = new CountDownLatch(1);
        CountDownLatch liberarEnvio = new CountDownLatch(1);

        try {
            Future<?> envio = ejecutor.submit(() -> new TransactionTemplate(transactionManager)
                    .executeWithoutResult(estado -> {
                        proyectoService.enviar(proyectoId, autorId);
                        envioAplicado.countDown();
                        esperar(liberarEnvio);
                    }));
            assertThat(envioAplicado.await(5, TimeUnit.SECONDS)).isTrue();

            CountDownLatch visibilidadIniciada = new CountDownLatch(1);
            Future<Throwable> visibilidad = ejecutor.submit(() -> {
                visibilidadIniciada.countDown();
                try {
                    adjuntoService.cambiarVisibilidad(adjuntoId, autorId, true);
                    return null;
                } catch (Throwable fallo) {
                    return fallo;
                }
            });
            assertThat(visibilidadIniciada.await(5, TimeUnit.SECONDS)).isTrue();

            assertThatThrownBy(() -> visibilidad.get(1, TimeUnit.SECONDS))
                    .isInstanceOf(TimeoutException.class);
            liberarEnvio.countDown();
            envio.get(5, TimeUnit.SECONDS);

            assertThat(visibilidad.get(5, TimeUnit.SECONDS))
                    .isInstanceOf(StateConflictException.class);
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT status FROM projects WHERE id = ?", String.class, proyectoId))
                    .isEqualTo("enviado");
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT is_public FROM attachments WHERE id = ?", Boolean.class, adjuntoId))
                    .isFalse();
        } finally {
            liberarEnvio.countDown();
            ejecutor.shutdownNow();
        }
    }

    private static void esperar(CountDownLatch barrera) {
        try {
            if (!barrera.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("La prueba no liberó la transacción de envío");
            }
        } catch (InterruptedException interrumpida) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("La prueba de concurrencia fue interrumpida", interrumpida);
        }
    }
}
