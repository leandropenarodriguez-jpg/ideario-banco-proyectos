package com.ideario.banco.notification.domain;

import com.ideario.banco.shared.domain.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.Objects;

@Entity
@Table(name = "notifications")
public class NotificationEntity extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "recipient_email", nullable = false, length = 320)
    private String recipientEmail;

    @Column(nullable = false, length = 100)
    private String type;

    @Column(nullable = false, length = 50)
    private String status;

    /** Aún no enviada. El envío real está fuera de la Fase 1. */
    public static final String PENDIENTE = "pendiente";

    protected NotificationEntity() {
    }

    private NotificationEntity(Long projectId, String recipientEmail, String type) {
        this.projectId = projectId;
        this.recipientEmail = recipientEmail;
        this.type = type;
        this.status = PENDIENTE;
    }

    /**
     * Deja constancia de un aviso que habría que enviar. Nace siempre pendiente:
     * quien implemente el envío en una fase posterior recorre estas filas, de
     * modo que nada de lo ocurrido en la Fase 1 se pierde.
     */
    public static NotificationEntity registrar(Long projectId, String recipientEmail, String type) {
        Objects.requireNonNull(projectId, "projectId");
        if (recipientEmail == null || recipientEmail.isBlank()) {
            throw new IllegalArgumentException("La notificación exige un destinatario");
        }
        Objects.requireNonNull(type, "type");
        return new NotificationEntity(projectId, recipientEmail.strip(), type);
    }

    public Long getId() {
        return id;
    }

    public Long getProjectId() {
        return projectId;
    }

    public String getRecipientEmail() {
        return recipientEmail;
    }

    public String getType() {
        return type;
    }

    public String getStatus() {
        return status;
    }

    /** Sin el correo destinatario: esta representación acaba en logs. */
    @Override
    public String toString() {
        return "NotificationEntity{id=" + id + ", projectId=" + projectId + ", status=" + status + "}";
    }
}
