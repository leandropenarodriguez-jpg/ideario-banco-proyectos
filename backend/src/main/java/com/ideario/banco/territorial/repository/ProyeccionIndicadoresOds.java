package com.ideario.banco.territorial.repository;

/** Filas planas de SQL que el servicio compone sin volver a agregar proyectos. */
public final class ProyeccionIndicadoresOds {

    private ProyeccionIndicadoresOds() {
    }

    public record Cobertura(
            long proyectosVisibles,
            long sinDeclaracion,
            long declaradoSinValidar,
            long validado) {
    }

    public record Fila(
            String grupoId,
            String grupoNombre,
            Double latitud,
            Double longitud,
            long proyectosUnicos,
            Short numeroOds,
            String nombreOds,
            String colorOds,
            long proyectosOds,
            long principales,
            long originadosEnSugerenciaAutomatica) {
    }
}
