package com.ideario.banco.notification.domain;

import com.ideario.banco.shared.domain.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;

/**
 * Aviso dentro del sistema para un destinatario concreto.
 *
 * <p>Lo único que cambia después de crearse es que se marca como leída. No hay
 * setters ni forma de reasignar el destinatario: una notificación que pudiera
 * cambiar de dueño sería una vía de fuga, no un aviso.
 */
@Entity
@Table(name = "user_notifications")
public class UserNotificationEntity extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "recipient_id", nullable = false)
    private Long recipientId;

    @Convert(converter = TipoNotificacionConverter.class)
    @Column(nullable = false, length = 40)
    private TipoNotificacion type;

    @Column(name = "project_id")
    private Long projectId;

    @Column(name = "target_user_id")
    private Long targetUserId;

    @Column(name = "read_at")
    private Instant readAt;

    protected UserNotificationEntity() {
    }

    private UserNotificationEntity(
            Long recipientId, TipoNotificacion type, Long projectId, Long targetUserId) {
        this.recipientId = recipientId;
        this.type = type;
        this.projectId = projectId;
        this.targetUserId = targetUserId;
    }

    /** Aviso que lleva a un proyecto. */
    public static UserNotificationEntity sobreProyecto(
            Long recipientId, TipoNotificacion tipo, Long proyectoId) {
        Objects.requireNonNull(proyectoId, "proyectoId");
        return new UserNotificationEntity(
                Objects.requireNonNull(recipientId, "recipientId"),
                Objects.requireNonNull(tipo, "tipo"), proyectoId, null);
    }

    /** Aviso que lleva a una cuenta. */
    public static UserNotificationEntity sobreCuenta(
            Long recipientId, TipoNotificacion tipo, Long cuentaId) {
        Objects.requireNonNull(cuentaId, "cuentaId");
        return new UserNotificationEntity(
                Objects.requireNonNull(recipientId, "recipientId"),
                Objects.requireNonNull(tipo, "tipo"), null, cuentaId);
    }

    /** Idempotente: volver a leer algo ya leído no mueve la fecha. */
    public void marcarLeida() {
        if (readAt == null) {
            readAt = Instant.now();
        }
    }

    public boolean estaLeida() {
        return readAt != null;
    }

    public Long getId() {
        return id;
    }

    public Long getRecipientId() {
        return recipientId;
    }

    public TipoNotificacion getType() {
        return type;
    }

    public Long getProjectId() {
        return projectId;
    }

    public Long getTargetUserId() {
        return targetUserId;
    }

    public Instant getReadAt() {
        return readAt;
    }

    @Override
    public String toString() {
        return "UserNotificationEntity{id=" + id + ", type=" + type + "}";
    }
}
