package com.ideario.banco.project.api;

import com.ideario.banco.project.domain.PasoDeBorrador;
import com.ideario.banco.project.repository.FilaDeProyectoPropio;
import java.time.Instant;

/** Proyecto propio tal como lo necesita la bandeja, sin datos redundantes del autor. */
public record ProyectoPropioResponse(
        Long id,
        String codigo,
        String titulo,
        Short ano,
        String categoria,
        Ubicacion ubicacion,
        String estado,
        /**
         * Marcador de lectura del borrador, con su posición ya resuelta para que
         * la pantalla no tenga que conocer el orden del formulario. Que el
         * número lo calcule el servidor evita la copia que siempre acaba
         * desincronizada: si mañana el formulario gana un paso, la bandeja dice
         * «de 6» sin que nadie la toque.
         */
        Paso paso,
        Instant creadoEl,
        Instant actualizadoEl,
        Instant recibidoEl) {

    public record Ubicacion(String departamento, String municipio) {
    }

    /** Dónde se quedó y de cuántos, para un «Paso 3 de 5» sin cuentas en el cliente. */
    public record Paso(String clave, int numero, int total) {
    }

    public static ProyectoPropioResponse de(FilaDeProyectoPropio fila) {
        // Tolerante y no estricto: la bandeja es una lista, y un marcador
        // ilegible en una fila no puede tumbar la página entera de las demás.
        PasoDeBorrador paso = PasoDeBorrador.desdeValorGuardado(fila.pasoGuardado());
        return new ProyectoPropioResponse(
                fila.id(),
                fila.codigo(),
                fila.titulo(),
                fila.ano(),
                fila.categoria(),
                new Ubicacion(fila.departamento(), fila.municipio()),
                fila.estado(),
                new Paso(paso.valorPersistido(), paso.numero(), PasoDeBorrador.total()),
                fila.creadoEl(),
                fila.actualizadoEl(),
                fila.recibidoEl());
    }
}
