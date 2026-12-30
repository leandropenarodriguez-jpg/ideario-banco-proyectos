package com.ideario.banco.ods.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ideario.banco.ods.domain.DeclaracionOds;
import com.ideario.banco.project.service.ProyectoService;
import com.ideario.banco.shared.error.StateConflictException;
import com.ideario.banco.support.IntegracionApiTest;
import com.ideario.banco.user.domain.RoleName;
import java.util.List;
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

class ConcurrenciaDeclaracionOdsTest extends IntegracionApiTest {

    @Autowired
    private GestionDeDeclaracionOdsService gestion;

    @Autowired
    private ProyectoService proyectoService;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private long autorId;
    private long proyectoId;

    @BeforeEach
    void preparar() {
        datos.limpiar();
        autorId = datos.crearUsuario(
                "concurrencia.ods@ideario.edu.co", "Autora Concurrente", "Clave.Segura1",
                RoleName.ESTUDIANTE, true, "aprobada");
        proyectoId = datos.crearProyecto(
                "PRY-ODS-CARRERA", "Proyecto concurrente", autorId, "borrador");
        jdbcTemplate.update("""
                UPDATE projects
                SET summary = 'Resumen suficiente',
                    problem_statement = 'Problema verificable',
                    general_objective = 'Objetivo general',
                    specific_objectives = ARRAY['Objetivo específico'],
                    methodology = 'Metodología verificable',
                    keywords = ARRAY['concurrencia'],
                    sdg_declaration_required = TRUE
                WHERE id = ?
                """, proyectoId);
        jdbcTemplate.update("""
                INSERT INTO attachments
                    (project_id, uploaded_by, original_name, stored_name,
                     content_type, size, is_public)
                VALUES (?, ?, 'principal.pdf', 'ods-concurrencia.pdf',
                        'application/pdf', 1024, FALSE)
                """, proyectoId, autorId);
        datos.otorgarConsentimiento(proyectoId, autorId);
        gestion.reemplazar(proyectoId, autorId, null, List.of(
                new DeclaracionOds.Contribucion(
                        (short) 4, true, "Amplía oportunidades educativas verificables.")));
    }

    @Test
    @Timeout(20)
    void enviarYReemplazarSerializanSobreLaFilaDelProyecto() throws Exception {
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

            CountDownLatch reemplazoIniciado = new CountDownLatch(1);
            Future<Throwable> reemplazo = ejecutor.submit(() -> {
                reemplazoIniciado.countDown();
                try {
                    gestion.reemplazar(proyectoId, autorId, 1, List.of(
                            new DeclaracionOds.Contribucion(
                                    (short) 11, true,
                                    "Mejora la sostenibilidad de la comunidad.")));
                    return null;
                } catch (Throwable fallo) {
                    return fallo;
                }
            });
            assertThat(reemplazoIniciado.await(5, TimeUnit.SECONDS)).isTrue();

            assertThatThrownBy(() -> reemplazo.get(1, TimeUnit.SECONDS))
                    .isInstanceOf(TimeoutException.class);
            liberarEnvio.countDown();
            envio.get(5, TimeUnit.SECONDS);

            assertThat(reemplazo.get(5, TimeUnit.SECONDS))
                    .isInstanceOf(StateConflictException.class);
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT status FROM projects WHERE id = ?", String.class, proyectoId))
                    .isEqualTo("enviado");
            assertThat(jdbcTemplate.queryForObject("""
                    SELECT COUNT(*) FROM project_sdg_declarations WHERE project_id = ?
                    """, Integer.class, proyectoId)).isOne();
            assertThat(jdbcTemplate.queryForObject("""
                    SELECT contribucion.sdg_number
                    FROM project_sdg_contributions contribucion
                    JOIN project_sdg_declarations declaracion
                      ON declaracion.id = contribucion.declaration_id
                    WHERE declaracion.project_id = ? AND declaracion.superseded_at IS NULL
                    """, Short.class, proyectoId)).isEqualTo((short) 4);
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
