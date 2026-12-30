package com.ideario.banco.analysis.api;

import com.ideario.banco.analysis.domain.ModoDeAnalisis;
import com.ideario.banco.analysis.domain.ProjectAnalysisEntity;
import java.time.Instant;

/** Contrato del análisis. Los identificadores viajan como texto. */
public final class RespuestasDeAnalisis {

    private RespuestasDeAnalisis() {
    }

    /**
     * Estado y resultado de un análisis.
     *
     * <p>{@code resultado} lleva la edición del administrador si existe, y
     * {@code editado} dice si lo que se está viendo es la versión humana.
     * {@code resultadoOriginal} conserva lo que dijo la máquina: sin él no se
     * podría comparar, que es justamente para lo que se guarda aparte.
     */
    public record AnalisisResponse(
            String id,
            String proyectoId,
            String estado,
            String resultado,
            String resultadoOriginal,
            boolean editado,
            String editadoPor,
            Instant editadoEl,
            String modelo,
            String versionDelPrompt,
            Integer unidadesEntrada,
            Integer unidadesSalida,
            Integer duracionMs,
            String motivoDelFallo,
            Instant terminadoEl,
            /*
             * Por dónde va el análisis, y solo mientras corre.
             *
             * Los tres son nulos salvo dentro de `en_proceso`, y eso es parte del
             * contrato: un análisis terminado con un «7 de 12» al lado obligaría a
             * quien lo lea a decidir cuál de los dos datos creer.
             *
             * Se añaden sin tocar `estado`, que ya está en uso en el frontend.
             */
            String fase,
            Integer progresoActual,
            Integer progresoTotal) {

        public static AnalisisResponse de(ProjectAnalysisEntity analisis) {
            return new AnalisisResponse(
                    String.valueOf(analisis.getId()),
                    String.valueOf(analisis.getProjectId()),
                    analisis.getStatus().valorPersistido(),
                    analisis.estaEditado() ? analisis.getEditedJson() : analisis.getResultJson(),
                    analisis.getResultJson(),
                    analisis.estaEditado(),
                    analisis.getEditedBy() == null ? null : String.valueOf(analisis.getEditedBy()),
                    analisis.getEditedAt(),
                    analisis.getModel(),
                    analisis.getPromptVersion(),
                    analisis.getInputUnits(),
                    analisis.getOutputUnits(),
                    analisis.getDurationMs(),
                    analisis.getFailureReason(),
                    analisis.getFinishedAt(),
                    analisis.getCurrentPhase() == null
                            ? null : analisis.getCurrentPhase().valorPersistido(),
                    analisis.getPhaseDone(),
                    analisis.getPhaseTotal());
        }
    }

    /** Lo que devuelve el lanzamiento: el análisis encolado, todavía sin resultado. */
    public record LanzamientoResponse(String id, String estado) {
    }

    /**
     * Configuración vigente.
     *
     * <p>{@code motorDisponible} y su motivo van aquí para que la interfaz pueda
     * decir «el análisis está en automático pero no hay clave configurada», que
     * es una situación real y confusa si solo se ve el modo.
     */
    public record ConfiguracionResponse(
            String modo, boolean motorDisponible, String motivoDeIndisponibilidad) {

        public static ConfiguracionResponse de(
                ModoDeAnalisis modo, boolean disponible, String motivo) {
            return new ConfiguracionResponse(
                    modo.valorPersistido(), disponible, disponible ? null : motivo);
        }
    }
}
