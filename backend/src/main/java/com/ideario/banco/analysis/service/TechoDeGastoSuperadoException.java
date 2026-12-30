package com.ideario.banco.analysis.service;

/**
 * El análisis se detuvo porque se pasó del techo de gasto configurado.
 *
 * <p>Existe para separarlo de {@link MotorNoDisponibleException}, con la que
 * compartía tipo, y la diferencia es de dinero. Aquella significa «no había
 * proveedor al que pagar» y por eso la ejecución se devuelve: el fallo fue
 * nuestro y cobrar por nuestra caída convierte nuestro problema en su factura.
 *
 * <p>Esto significa lo contrario. Al superar el techo, <strong>el proveedor ya
 * respondió y ya cobró</strong> todos los bloques hasta ahí. Devolver la
 * ejecución además de haber pagado era perder dos veces, y era repetible a
 * voluntad: bastaba un proyecto con adjuntos por encima del techo.
 *
 * <p>Se sigue deteniendo el análisis entero en vez de entregar lo analizado hasta
 * el corte, por la razón que ya estaba escrita: un resultado que solo miró la
 * mitad de los bloques se lee como si los hubiera mirado todos.
 */
public class TechoDeGastoSuperadoException extends RuntimeException {

    public TechoDeGastoSuperadoException(String mensaje) {
        super(mensaje);
    }
}
