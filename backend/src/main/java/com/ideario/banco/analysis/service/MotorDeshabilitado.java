package com.ideario.banco.analysis.service;

import com.ideario.banco.shared.config.AnalisisProperties;

/**
 * Motor que no analiza nada y lo dice.
 *
 * <p>Es lo que hay cuando falta la clave o el endpoint del proveedor. El sistema
 * arranca igual y el administrador recibe un motivo comprensible al intentar
 * analizar, en vez de una excepción sin contexto o de un contexto de Spring que
 * no levanta. El análisis es un módulo de Fase 2, no un requisito para tener el
 * banco de proyectos en pie.
 */
public class MotorDeshabilitado implements MotorDeAnalisis {

    private final String motivo;

    public MotorDeshabilitado(String motivo) {
        this.motivo = motivo;
    }

    public static MotorDeshabilitado porFaltaDeConfiguracion(AnalisisProperties propiedades) {
        return new MotorDeshabilitado(motivoDe(propiedades));
    }

    /**
     * El texto vive aquí y no en cada implementación para que el adaptador y
     * este digan exactamente lo mismo: el administrador no tiene por qué
     * descubrir que hay dos formas de contarle lo mismo.
     */
    public static String motivoDe(AnalisisProperties propiedades) {
        if (!propiedades.estaConfigurado()) {
            return "El análisis por IA está deshabilitado: falta configurar la clave del "
                    + "proveedor en app.analisis.api-key.";
        }
        if (!propiedades.tieneEndpoint()) {
            return "El análisis por IA no tiene ningún proveedor conectado: falta "
                    + "app.analisis.endpoint.";
        }
        return "";
    }

    @Override
    public boolean estaDisponible() {
        return false;
    }

    @Override
    public String motivoDeIndisponibilidad() {
        return motivo;
    }

    @Override
    public RespuestaDelMotor analizar(String instruccion, String insumo, String esquemaJson) {
        throw new MotorNoDisponibleException(motivo);
    }
}
