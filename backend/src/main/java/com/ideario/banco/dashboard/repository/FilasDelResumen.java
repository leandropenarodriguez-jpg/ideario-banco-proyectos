package com.ideario.banco.dashboard.repository;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Proyecciones de solo lectura del resumen. El panel cruza siete tablas de
 * cinco módulos distintos: se leen como datos planos para no importar ninguna
 * entidad ajena a este módulo.
 */
public final class FilasDelResumen {

    private FilasDelResumen() {
    }

    public record ConteoDeEstado(String estado, int total) {
    }

    public record ConteoDeCategoria(String clave, String etiqueta, int total) {
    }

    public record EnvioMensual(LocalDate mes, int total) {
    }

    public record Actividad(
            String id,
            String tipo,
            String tituloProyecto,
            String codigoProyecto,
            String actor,
            Instant fecha) {
    }

    public record ProyectoReciente(
            Long id,
            String codigo,
            String titulo,
            String categoria,
            String departamento,
            String municipio,
            String estado,
            Long autorId,
            String autorNombre,
            String autorRol,
            Instant publicadoEl) {
    }

    public record Totales(
            int proyectos,
            int proyectosDelMes,
            int usuarios,
            int profesoresPendientes) {
    }
}
