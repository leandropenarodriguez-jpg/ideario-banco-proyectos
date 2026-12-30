package com.ideario.banco.analysis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ideario.banco.analysis.domain.EstadoDelAnalisis;
import com.ideario.banco.analysis.domain.FaseDelAnalisis;
import com.ideario.banco.analysis.domain.ProjectAnalysisEntity;
import com.ideario.banco.analysis.repository.ProjectAnalysisRepository;
import com.ideario.banco.analysis.service.BarridoDeAnalisisColgados;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

/** Pruebas unitarias de la barrida que desbloquea análisis colgados o pendientes abandonados. */
class BarridoDeAnalisisColgadosTest {

    private ProjectAnalysisRepository repositorio;
    private BarridoDeAnalisisColgados barrido;

    @BeforeEach
    void preparar() {
        repositorio = Mockito.mock(ProjectAnalysisRepository.class);
        when(repositorio.colgadosDesdeAntesDe(any(), any())).thenReturn(List.of());
        when(repositorio.pendientesDesdeAntesDe(any(), any())).thenReturn(List.of());
        barrido = new BarridoDeAnalisisColgados(repositorio, 30);
    }

    @Test
    @DisplayName("Marca fallido y guarda el análisis colgado en proceso")
    void rescataElColgado() {
        ProjectAnalysisEntity colgado = enProceso();
        when(repositorio.colgadosDesdeAntesDe(any(), any())).thenReturn(List.of(colgado));

        int rescatados = barrido.rescatarLosColgados(Instant.now());

        assertThat(rescatados).isEqualTo(1);
        assertThat(colgado.getStatus()).isEqualTo(EstadoDelAnalisis.FALLIDO);
        assertThat(colgado.getFailureReason()).contains("se detuvo");
        verify(repositorio).saveAll(List.of(colgado));
    }

    @Test
    @DisplayName("También rescata análisis que quedaron abandonados en pendiente")
    void rescataPendientesAbandonados() {
        ProjectAnalysisEntity pendiente = ProjectAnalysisEntity.encolar(9L);
        when(repositorio.pendientesDesdeAntesDe(any(), any())).thenReturn(List.of(pendiente));

        int rescatados = barrido.rescatarLosColgados(Instant.now());

        assertThat(rescatados).isEqualTo(1);
        assertThat(pendiente.getStatus()).isEqualTo(EstadoDelAnalisis.FALLIDO);
        verify(repositorio).saveAll(List.of(pendiente));
    }

    @Test
    @DisplayName("No toca nada cuando no hay ninguno colgado ni pendiente abandonado")
    void noHayColgados() {
        assertThat(barrido.rescatarLosColgados(Instant.now())).isZero();
        verify(repositorio, never()).saveAll(any());
    }

    @Test
    @DisplayName("El rescate deja el análisis sin fase ni progreso parcial")
    void limpiaLaFaseAlRescatar() {
        ProjectAnalysisEntity colgado = enProceso();
        colgado.avanzarFase(FaseDelAnalisis.EVALUACION, 10);
        colgado.registrarProgreso(4);
        when(repositorio.colgadosDesdeAntesDe(any(), any())).thenReturn(List.of(colgado));

        barrido.rescatarLosColgados(Instant.now());

        assertThat(colgado.getCurrentPhase()).isNull();
        assertThat(colgado.getPhaseDone()).isNull();
    }

    @Test
    @DisplayName("Consulta por en_proceso y pendiente usando el límite del umbral")
    void consultaConElUmbral() {
        Instant ahora = Instant.parse("2026-08-18T03:00:00Z");

        barrido.rescatarLosColgados(ahora);

        Instant limite = ahora.minus(Duration.ofMinutes(30));
        verify(repositorio).colgadosDesdeAntesDe(EstadoDelAnalisis.EN_PROCESO, limite);
        verify(repositorio).pendientesDesdeAntesDe(EstadoDelAnalisis.PENDIENTE, limite);
    }

    private static ProjectAnalysisEntity enProceso() {
        ProjectAnalysisEntity analisis = ProjectAnalysisEntity.encolar(7L);
        analisis.empezar();
        return analisis;
    }
}
