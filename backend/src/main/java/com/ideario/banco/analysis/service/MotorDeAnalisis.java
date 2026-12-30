package com.ideario.banco.analysis.service;

/**
 * Puerto hacia el modelo de lenguaje que analiza los proyectos (Planeación §8).
 *
 * <p>La aplicación depende de esta abstracción y jamás del SDK de un proveedor,
 * igual que {@code AlmacenamientoObjetos} con S3: cambiar de modelo debe ser un
 * cambio de configuración, no de código.
 *
 * <p>El puerto recibe y devuelve <strong>texto</strong>. Ni el esquema de la
 * rúbrica ni la verificación de citas viven aquí: son reglas del sistema, no
 * del proveedor, y meterlas en el adaptador obligaría a reimplementarlas en
 * cada uno.
 */
public interface MotorDeAnalisis {

    /**
     * Indica si el motor puede usarse. Falso cuando no hay clave configurada o
     * cuando el cortafuegos lo ha deshabilitado por fallos sostenidos.
     *
     * <p>Se consulta antes de lanzar un análisis para poder responder con un
     * motivo comprensible en vez de dejar reventar la llamada.
     */
    boolean estaDisponible();

    /** Por qué no está disponible, para decírselo al administrador. */
    String motivoDeIndisponibilidad();

    /**
     * Ejecuta una petición al modelo.
     *
     * @param instruccion  qué se le pide, ya compuesto por el sistema
     * @param insumo       la ficha y el texto del bloque a analizar
     * @param esquemaJson  esquema estricto al que debe ceñirse la respuesta
     * @return la respuesta cruda más lo que hace falta para auditar el coste
     * @throws MotorNoDisponibleException si el motor está apagado o el
     *                                    proveedor falla de forma no recuperable
     */
    RespuestaDelMotor analizar(String instruccion, String insumo, String esquemaJson);
}
