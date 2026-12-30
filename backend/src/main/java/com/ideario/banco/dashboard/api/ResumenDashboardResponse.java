package com.ideario.banco.dashboard.api;

import java.time.Instant;
import java.util.List;

/** Contrato literal que consume el panel del administrador. */
public record ResumenDashboardResponse(
        List<Indicador> indicadores,
        List<PuntoMensual> enviosPorMes,
        List<ConteoPorClave> porEstado,
        List<ConteoPorClave> porCategoria,
        List<Actividad> actividadReciente,
        List<ProyectoResumen> proyectosRecientes) {

    /** El orden importa: el frontend asigna el icono por posición. */
    public record Indicador(String etiqueta, int valor, String nota) {
    }

    public record PuntoMensual(String mes, int valor) {
    }

    /** {@code clave} construye el nombre de la clase CSS en el frontend. */
    public record ConteoPorClave(String clave, String etiqueta, int valor) {
    }

    public record Actividad(
            String id, String tipo, String descripcion, String codigoProyecto, Instant fecha) {
    }

    public record ProyectoResumen(
            Long id,
            String codigo,
            String titulo,
            String categoria,
            Ubicacion ubicacion,
            String estado,
            Autor autor,
            Instant publicadoEl) {
    }

    public record Ubicacion(String departamento, String municipio) {
    }

    /** Solo lo publicable: ni correo ni estado de cuenta (RN-010). */
    public record Autor(Long id, String nombre, String tipoAutor) {
    }
}
