package com.ideario.banco.support;

import com.ideario.banco.analysis.service.MotorDeAnalisis;
import com.ideario.banco.analysis.service.MotorNoDisponibleException;
import com.ideario.banco.analysis.service.RespuestaDelMotor;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * Motor de mentira, reproducible.
 *
 * <p>Existe para que la suite entera corra <strong>sin llamar a ningún
 * proveedor externo ni gastar dinero</strong>, que es un criterio explícito de
 * verificación del bloque. Devuelve lo que se le encole, así que cada prueba
 * describe el escenario que quiere: una salida válida, una que no cumple el
 * esquema, una con citas inventadas o una caída del proveedor.
 *
 * <p>Está en las fuentes de prueba a propósito. Un motor que devuelve respuestas
 * fijas no tiene por qué poder desplegarse: si viviera en `main`, bastaría una
 * configuración equivocada para que producción analizara con respuestas de
 * mentira sin que nada fallara.
 */
public class MotorDeAnalisisDeterminista implements MotorDeAnalisis {

    private final Deque<String> respuestas = new ArrayDeque<>();
    private boolean disponible = true;
    private String motivo = "";
    private int llamadas;

    /** Encola una respuesta cruda; se sirven en orden. */
    public MotorDeAnalisisDeterminista devolviendo(String... contenidos) {
        respuestas.addAll(List.of(contenidos));
        return this;
    }

    /**
     * Vuelve al estado inicial. Hace falta cuando el motor se aporta como bean:
     * el contexto se comparte entre métodos de prueba, y un motor apagado por
     * uno dejaría a los siguientes analizando otra cosa.
     */
    public MotorDeAnalisisDeterminista vaciar() {
        respuestas.clear();
        disponible = true;
        motivo = "";
        llamadas = 0;
        return this;
    }

    public MotorDeAnalisisDeterminista apagado(String motivo) {
        this.disponible = false;
        this.motivo = motivo;
        return this;
    }

    /** Cuántas veces se llamó, para comprobar reintentos y cortafuegos. */
    public int llamadas() {
        return llamadas;
    }

    @Override
    public boolean estaDisponible() {
        return disponible;
    }

    @Override
    public String motivoDeIndisponibilidad() {
        return motivo;
    }

    @Override
    public RespuestaDelMotor analizar(String instruccion, String insumo, String esquemaJson) {
        llamadas++;
        if (!disponible) {
            throw new MotorNoDisponibleException(motivo);
        }
        if (respuestas.isEmpty()) {
            throw new IllegalStateException(
                    "El motor determinista se quedó sin respuestas encoladas: la prueba pidió "
                            + llamadas + " análisis y encoló menos");
        }
        String contenido = respuestas.poll();
        return new RespuestaDelMotor(contenido, "motor-determinista", 100, 50, 1L);
    }
}
