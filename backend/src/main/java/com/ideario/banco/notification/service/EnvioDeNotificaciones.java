package com.ideario.banco.notification.service;

/**
 * Frontera del envío de avisos.
 *
 * <p>Está declarada y <strong>no implementada a propósito</strong>: el correo
 * queda fuera de la Fase 1. Existe para que el día que se conecte un proveedor
 * no haya que tocar el servicio de validación, solo aportar una implementación
 * y recorrer las notificaciones pendientes.
 *
 * <p>Nadie la inyecta todavía. Declararla sin implementación y sin consumidores
 * es deliberado: cablear el hueco documenta la decisión mejor que un comentario.
 */
public interface EnvioDeNotificaciones {

    /**
     * @param destinatario correo del autor del proyecto
     * @param tipo         clave del aviso, espejo de {@code notifications.type}
     */
    void enviar(Long proyectoId, String destinatario, String tipo);
}
