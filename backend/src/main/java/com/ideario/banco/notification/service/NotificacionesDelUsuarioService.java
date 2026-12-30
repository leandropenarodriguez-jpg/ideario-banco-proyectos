package com.ideario.banco.notification.service;

import com.ideario.banco.notification.domain.TipoNotificacion;
import com.ideario.banco.notification.domain.UserNotificationEntity;
import com.ideario.banco.notification.repository.BandejaDeNotificaciones;
import com.ideario.banco.notification.repository.BandejaDeNotificaciones.FilaDeNotificacion;
import com.ideario.banco.notification.repository.UserNotificationRepository;
import com.ideario.banco.shared.error.ResourceNotFoundException;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Notificaciones dentro del sistema (bloque 2.C).
 *
 * <p>Los métodos de registro los llaman los servicios que ya ejecutan la
 * transición, dentro de su misma transacción: si la transición se deshace, el
 * aviso tampoco existió. Ningún controlador los invoca.
 *
 * <p>Es un canal distinto del correo, que vive en {@code NotificacionService} y
 * su cola {@code notifications}. Comparten el hecho que los dispara y nada más:
 * el correo avisa fuera del sistema y esto avisa dentro.
 */
@Service
public class NotificacionesDelUsuarioService {

    private final UserNotificationRepository notificacionRepository;
    private final BandejaDeNotificaciones bandeja;

    public NotificacionesDelUsuarioService(
            UserNotificationRepository notificacionRepository, BandejaDeNotificaciones bandeja) {
        this.notificacionRepository = notificacionRepository;
        this.bandeja = bandeja;
    }

    // ----- Lectura -----------------------------------------------------------

    @Transactional(readOnly = true)
    public Page<FilaDeNotificacion> listar(Long destinatarioId, Pageable paginacion) {
        List<FilaDeNotificacion> filas = bandeja.de(
                destinatarioId, paginacion.getPageSize(), paginacion.getOffset());
        return new PageImpl<>(filas, paginacion, bandeja.total(destinatarioId));
    }

    @Transactional(readOnly = true)
    public long noLeidas(Long destinatarioId) {
        return notificacionRepository.countByRecipientIdAndReadAtIsNull(destinatarioId);
    }

    /** Una notificación ajena no existe para quien pregunta: 404, nunca 403. */
    @Transactional
    public void marcarLeida(Long notificacionId, Long destinatarioId) {
        notificacionRepository.findByIdAndRecipientId(notificacionId, destinatarioId)
                .orElseThrow(() -> new ResourceNotFoundException("La notificación no existe"))
                .marcarLeida();
    }

    /** Borra una notificación propia; una ajena se comporta como inexistente. */
    @Transactional
    public void eliminar(Long notificacionId, Long destinatarioId) {
        int eliminadas = notificacionRepository.eliminarPropia(notificacionId, destinatarioId);
        if (eliminadas == 0) {
            throw new ResourceNotFoundException("La notificación no existe");
        }
    }

    @Transactional
    public void eliminarTodas(Long destinatarioId) {
        notificacionRepository.eliminarTodasPropias(destinatarioId);
    }
    @Transactional
    public void marcarTodasLeidas(Long destinatarioId) {
        notificacionRepository.marcarTodasComoLeidas(destinatarioId);
    }

    // ----- Registro, desde las transiciones ----------------------------------

    /** Aviso al autor sobre su propio proyecto. */
    @Transactional
    public void avisarAlAutor(Long autorId, TipoNotificacion tipo, Long proyectoId) {
        if (autorId == null) {
            return;
        }
        notificacionRepository.save(
                UserNotificationEntity.sobreProyecto(autorId, tipo, proyectoId));
    }

    /**
     * Aviso a un grupo, para el trabajo que no es de nadie en particular: lo que
     * entra a la bandeja o una cuenta por resolver.
     */
    @Transactional
    public void avisarSobreProyecto(
            Collection<Long> destinatarios, TipoNotificacion tipo, Long proyectoId) {
        for (Long destinatarioId : destinatarios) {
            notificacionRepository.save(
                    UserNotificationEntity.sobreProyecto(destinatarioId, tipo, proyectoId));
        }
    }

    @Transactional
    public void avisarSobreCuenta(
            Collection<Long> destinatarios, TipoNotificacion tipo, Long cuentaId) {
        for (Long destinatarioId : destinatarios) {
            notificacionRepository.save(
                    UserNotificationEntity.sobreCuenta(destinatarioId, tipo, cuentaId));
        }
    }
}
