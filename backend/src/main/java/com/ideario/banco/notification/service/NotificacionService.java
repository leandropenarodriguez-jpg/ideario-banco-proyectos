package com.ideario.banco.notification.service;

import com.ideario.banco.notification.domain.NotificationEntity;
import com.ideario.banco.notification.repository.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Puerta de entrada del módulo `notification`.
 *
 * <p>En la Fase 1 solo deja la fila pendiente: no envía nada. La fila se
 * escribe dentro de la transacción de quien decide, así que un aviso jamás
 * queda registrado por una decisión que terminó en rollback.
 */
@Service
public class NotificacionService {

    private static final Logger LOGGER = LoggerFactory.getLogger(NotificacionService.class);

    private final NotificationRepository notificationRepository;

    public NotificacionService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    /**
     * Un proyecto sin destinatario conocido no aborta la decisión: la decisión
     * del administrador es el hecho importante y el aviso es accesorio. Se deja
     * traza para que la ausencia no pase inadvertida.
     */
    @Transactional
    public void registrarPendiente(Long proyectoId, String destinatario, String tipo) {
        if (destinatario == null || destinatario.isBlank()) {
            LOGGER.warn("Proyecto {}: sin destinatario para el aviso '{}'; no se registra",
                    proyectoId, tipo);
            return;
        }
        notificationRepository.save(
                NotificationEntity.registrar(proyectoId, destinatario, tipo));
    }
}
