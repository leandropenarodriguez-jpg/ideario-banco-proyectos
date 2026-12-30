package com.ideario.banco.notification.domain;

import java.util.HashMap;
import java.util.Map;

/**
 * Avisos que el sistema deja dentro de la aplicación, espejo del CHECK de
 * {@code user_notifications.type}.
 *
 * <p>Cada tipo declara <strong>a qué audiencia pertenece</strong>. Las tres no
 * se solapan: un autor no ve trabajo de administración y un administrador no ve
 * el detalle del proyecto ajeno como si fuera suyo. Tenerlo en el enum evita
 * que la regla se disperse en condicionales por los servicios.
 */
public enum TipoNotificacion {

    PROYECTO_DEVUELTO("proyecto_devuelto", Audiencia.AUTOR),
    PROYECTO_APROBADO("proyecto_aprobado", Audiencia.AUTOR),
    PROYECTO_RECHAZADO("proyecto_rechazado", Audiencia.AUTOR),
    PROYECTO_PUBLICADO("proyecto_publicado", Audiencia.AUTOR),
    PUBLICACION_RETIRADA("publicacion_retirada", Audiencia.AUTOR),
    OBSERVACION_NUEVA("observacion_nueva", Audiencia.AUTOR),

    PROYECTO_EN_BANDEJA("proyecto_en_bandeja", Audiencia.ADMINISTRADOR),
    CUENTA_POR_APROBAR("cuenta_por_aprobar", Audiencia.ADMINISTRADOR),
    /**
     * Lleva parado más del plazo. Tipo propio y no una reutilización de
     * {@link #PROYECTO_EN_BANDEJA}: «entró algo nuevo» y «esto lleva parado» son
     * cosas distintas, y una campana que dice una por otra se deja de leer.
     */
    ESPERA_EXCESIVA("espera_excesiva", Audiencia.ADMINISTRADOR),

    DECISION_REVERSIBLE("decision_reversible", Audiencia.NIVEL_SUPERIOR),
    AUTOAPROBACION_REGISTRADA("autoaprobacion_registrada", Audiencia.NIVEL_SUPERIOR);

    /** Quién recibe cada aviso. Nunca se solapan. */
    public enum Audiencia {
        AUTOR,
        ADMINISTRADOR,
        NIVEL_SUPERIOR
    }

    private static final Map<String, TipoNotificacion> POR_VALOR_PERSISTIDO;

    static {
        Map<String, TipoNotificacion> porValor = new HashMap<>();
        for (TipoNotificacion tipo : values()) {
            porValor.put(tipo.valorPersistido, tipo);
        }
        POR_VALOR_PERSISTIDO = Map.copyOf(porValor);
    }

    private final String valorPersistido;
    private final Audiencia audiencia;

    TipoNotificacion(String valorPersistido, Audiencia audiencia) {
        this.valorPersistido = valorPersistido;
        this.audiencia = audiencia;
    }

    public String valorPersistido() {
        return valorPersistido;
    }

    public Audiencia audiencia() {
        return audiencia;
    }

    public static TipoNotificacion desdeValorPersistido(String valor) {
        TipoNotificacion tipo = POR_VALOR_PERSISTIDO.get(valor);
        if (tipo == null) {
            throw new IllegalArgumentException("Tipo de notificación desconocido: " + valor);
        }
        return tipo;
    }
}
