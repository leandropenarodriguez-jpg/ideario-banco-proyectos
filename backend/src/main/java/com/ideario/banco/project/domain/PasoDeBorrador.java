package com.ideario.banco.project.domain;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Paso del formulario en el que el autor dejó su borrador.
 *
 * <p>Es un <strong>marcador de lectura</strong>, no un estado del flujo. No
 * concede ni niega nada: quién puede editar y hasta cuándo lo sigue decidiendo
 * {@link ProjectStatus}, y un borrador marcado en el último paso no está más
 * cerca de enviarse que uno marcado en el primero. Mezclar las dos cosas
 * convertiría un dato de comodidad en una barrera, y una barrera que el propio
 * usuario mueve no es una barrera.
 *
 * <p>El orden de las constantes es el de la pantalla, y de ahí salen el número
 * y el total del «paso N de M» que se enseña en la bandeja. Por eso el valor
 * persistido es la clave y no la posición: insertar {@code PUNTO} en cuarto
 * lugar no reescribió en silencio dónde se quedaron los borradores de todo el
 * mundo, que es lo que habría pasado con un número.
 */
public enum PasoDeBorrador {

    IDENTIFICACION("identificacion"),
    FORMULACION("formulacion"),
    UBICACION("ubicacion"),
    PUNTO("punto"),
    DOCUMENTOS("documentos"),
    ENVIO("envio");

    private static final Map<String, PasoDeBorrador> POR_VALOR_PERSISTIDO;

    static {
        Map<String, PasoDeBorrador> porValor = new HashMap<>();
        for (PasoDeBorrador paso : values()) {
            porValor.put(paso.valorPersistido, paso);
        }
        POR_VALOR_PERSISTIDO = Collections.unmodifiableMap(porValor);
    }

    private final String valorPersistido;

    PasoDeBorrador(String valorPersistido) {
        this.valorPersistido = valorPersistido;
    }

    /** Valor almacenado en {@code projects.draft_step}, restringido por CHECK. */
    public String valorPersistido() {
        return valorPersistido;
    }

    /** Dónde empieza el formulario cuando no hay nada guardado. */
    public static PasoDeBorrador primero() {
        return IDENTIFICACION;
    }

    /** Cuántos pasos tiene el formulario, para el «paso N de {@code total}». */
    public static int total() {
        return values().length;
    }

    /** Posición humana, empezando en uno. */
    public int numero() {
        return ordinal() + 1;
    }

    /**
     * Traduce lo que llega de fuera. Estricto a propósito: un valor que no
     * existe es una petición mal formada y se responde 400, no se corrige por
     * cuenta propia. Aceptar cualquier cosa y caer al primer paso convertiría un
     * error del cliente en un salto silencioso al principio del formulario, que
     * es exactamente lo que el autor no entendería.
     */
    public static PasoDeBorrador desdeValorPersistido(String valor) {
        PasoDeBorrador paso = POR_VALOR_PERSISTIDO.get(valor);
        if (paso == null) {
            throw new IllegalArgumentException("Paso de borrador desconocido: " + valor);
        }
        return paso;
    }

    /**
     * Traduce lo que sale de la base, donde un valor imposible solo puede venir
     * de haber retirado un paso sin migrar sus filas. Aquí <strong>no</strong>
     * se lanza: el peor caso de tolerar es que alguien empiece por el principio,
     * y el de no tolerar es que no pueda abrir su borrador nunca más.
     *
     * <p>Es la diferencia con {@link ProjectStatus}, que sí revienta ante un
     * valor desconocido y debe hacerlo: allí el valor decide quién puede tocar
     * el proyecto y adivinarlo sería un fallo de seguridad. Un marcador de
     * lectura no decide nada.
     */
    public static PasoDeBorrador desdeValorGuardado(String valor) {
        PasoDeBorrador paso = POR_VALOR_PERSISTIDO.get(valor);
        return paso == null ? primero() : paso;
    }
}
