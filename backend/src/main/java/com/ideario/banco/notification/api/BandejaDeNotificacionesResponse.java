package com.ideario.banco.notification.api;

import java.util.List;
import org.springframework.data.web.PagedModel;

/**
 * Lo que devuelve el listado: la página y el conteo de no leídas.
 *
 * <p>Van juntos porque la campana necesita las dos cosas a la vez y separarlas
 * costaría dos viajes en cada carga de página. Que el conteo sea del
 * destinatario entero y no de la página es deliberado: la campana cuenta lo que
 * hay, no lo que se está mirando.
 */
public record BandejaDeNotificacionesResponse(
        List<NotificacionResponse> content,
        PagedModel.PageMetadata page,
        long noLeidas) {
}
