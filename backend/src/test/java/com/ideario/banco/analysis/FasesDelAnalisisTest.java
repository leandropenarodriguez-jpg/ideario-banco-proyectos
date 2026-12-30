package com.ideario.banco.analysis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ideario.banco.analysis.domain.FaseDelAnalisis;
import com.ideario.banco.analysis.domain.ProjectAnalysisEntity;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Las fases y el latido, en el dominio.
 *
 * <p>Sin Spring ni base de datos: son invariantes de la entidad, y comprobarlas
 * aquí las ata al sitio donde de verdad se sostienen.
 */
class FasesDelAnalisisTest {

    private static final Duration UMBRAL = Duration.ofMinutes(30);

    @Test
    @DisplayName("Un análisis recién encolado no está en ninguna fase ni cuenta como colgado")
    void reciennacido() {
        ProjectAnalysisEntity analisis = ProjectAnalysisEntity.encolar(1L);

        assertThat(analisis.getCurrentPhase()).isNull();
        assertThat(analisis.estaColgado(Instant.now(), UMBRAL)).isFalse();
    }

    @Test
    @DisplayName("Al empezar late, y entra en fase con su denominador")
    void empiezaYEntraEnFase() {
        ProjectAnalysisEntity analisis = enProceso();
        assertThat(analisis.getLastHeartbeatAt()).isNotNull();

        analisis.avanzarFase(FaseDelAnalisis.EXTRACCION, 3);

        assertThat(analisis.getCurrentPhase()).isEqualTo(FaseDelAnalisis.EXTRACCION);
        assertThat(analisis.getPhaseTotal()).isEqualTo(3);
        assertThat(analisis.getPhaseDone()).isZero();
    }

    @Test
    @DisplayName("Cambiar de fase reinicia el contador")
    void cambiarDeFaseReinicia() {
        ProjectAnalysisEntity analisis = enProceso();
        analisis.avanzarFase(FaseDelAnalisis.EXTRACCION, 3);
        analisis.registrarProgreso(3);

        analisis.avanzarFase(FaseDelAnalisis.EVALUACION, 12);

        assertThat(analisis.getPhaseDone()).isZero();
        assertThat(analisis.getPhaseTotal()).isEqualTo(12);
    }

    /** Un proyecto sin adjuntos no tiene nada que extraer, y eso no es un error. */
    @Test
    @DisplayName("Una fase de cero unidades es válida")
    void faseVacia() {
        ProjectAnalysisEntity analisis = enProceso();

        analisis.avanzarFase(FaseDelAnalisis.EXTRACCION, 0);

        assertThat(analisis.getPhaseTotal()).isZero();
        assertThat(analisis.getPhaseDone()).isZero();
    }

    @Test
    @DisplayName("El progreso no puede superar el total de su fase")
    void progresoFueraDeRango() {
        ProjectAnalysisEntity analisis = enProceso();
        analisis.avanzarFase(FaseDelAnalisis.EVALUACION, 5);

        assertThatThrownBy(() -> analisis.registrarProgreso(6))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("6 de 5");
        assertThatThrownBy(() -> analisis.registrarProgreso(-1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("No se puede registrar progreso sin una fase en curso")
    void progresoSinFase() {
        ProjectAnalysisEntity analisis = enProceso();

        assertThatThrownBy(() -> analisis.registrarProgreso(1))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ninguna fase en curso");
    }

    @Test
    @DisplayName("Un análisis que ya terminó no admite fases ni progreso")
    void terminadoNoAdmiteFases() {
        ProjectAnalysisEntity analisis = enProceso();
        analisis.fallar("se rompió");

        assertThatThrownBy(() -> analisis.avanzarFase(FaseDelAnalisis.EVALUACION, 3))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> analisis.registrarProgreso(1))
                .isInstanceOf(IllegalStateException.class);
    }

    /**
     * Conservar la fase de un análisis terminado dejaría en la respuesta un
     * «evaluación, 7 de 12» junto a un «completado», y quien lo leyera no sabría
     * cuál de los dos creer.
     */
    @Test
    @DisplayName("Al terminar se borra la fase, en los tres finales")
    void alTerminarSeBorraLaFase() {
        ProjectAnalysisEntity fallido = enProceso();
        fallido.avanzarFase(FaseDelAnalisis.EVALUACION, 12);
        fallido.registrarProgreso(7);
        fallido.fallar("se rompió");
        assertThat(fallido.getCurrentPhase()).isNull();
        assertThat(fallido.getPhaseDone()).isNull();

        ProjectAnalysisEntity completado = enProceso();
        completado.avanzarFase(FaseDelAnalisis.EVALUACION, 12);
        completado.completar("{}", "modelo", "v1", 10, 5, 1000L);
        assertThat(completado.getCurrentPhase()).isNull();

        ProjectAnalysisEntity descartado = enProceso();
        descartado.avanzarFase(FaseDelAnalisis.EXTRACCION, 2);
        descartado.descartar();
        assertThat(descartado.getCurrentPhase()).isNull();
    }

    @Test
    @DisplayName("Está colgado si su último latido es más viejo que el umbral")
    void colgadoPorLatidoViejo() {
        ProjectAnalysisEntity analisis = enProceso();
        Instant muyDespues = Instant.now().plus(Duration.ofHours(2));

        assertThat(analisis.estaColgado(muyDespues, UMBRAL)).isTrue();
        assertThat(analisis.estaColgado(Instant.now(), UMBRAL)).isFalse();
    }

    /**
     * La barrida existe para desbloquear proyectos, no para matar trabajo lento.
     * Un análisis que sigue latiendo no se toca aunque lleve horas.
     */
    @Test
    @DisplayName("Un análisis que late no está colgado, por mucho que lleve")
    void elQueLateNoEstaColgado() {
        ProjectAnalysisEntity analisis = enProceso();
        analisis.avanzarFase(FaseDelAnalisis.EVALUACION, 100);
        analisis.registrarProgreso(50);

        assertThat(analisis.estaColgado(Instant.now(), UMBRAL)).isFalse();
    }

    @Test
    @DisplayName("Un análisis terminado nunca está colgado")
    void terminadoNoEstaColgado() {
        ProjectAnalysisEntity analisis = enProceso();
        analisis.fallar("se rompió");

        assertThat(analisis.estaColgado(
                Instant.now().plus(Duration.ofDays(7)), UMBRAL)).isFalse();
    }

    @Test
    @DisplayName("La fase se traduce a su clave persistida y vuelve")
    void traduccionDeLaFase() {
        for (FaseDelAnalisis fase : FaseDelAnalisis.values()) {
            assertThat(FaseDelAnalisis.desdeValorPersistido(fase.valorPersistido()))
                    .isEqualTo(fase);
        }
        assertThatThrownBy(() -> FaseDelAnalisis.desdeValorPersistido("sintesis"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static ProjectAnalysisEntity enProceso() {
        ProjectAnalysisEntity analisis = ProjectAnalysisEntity.encolar(1L);
        analisis.empezar();
        return analisis;
    }
}
