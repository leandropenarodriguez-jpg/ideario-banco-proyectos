package com.ideario.banco.user.domain;

import com.ideario.banco.shared.domain.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.Objects;

/**
 * Bitácora de operaciones sobre cuentas: quién, sobre quién, qué y cuándo.
 *
 * <p>Es de solo añadir. No tiene métodos de modificación ni de borrado, y es
 * deliberado: una auditoría que se puede editar no es auditoría. La fecha la
 * pone {@code created_at} por la auditoría de JPA, no el llamador.
 */
@Entity
@Table(name = "account_audit_log")
public class AccountAuditLogEntity extends AuditableEntity {

    /** Acciones registrables, espejo del CHECK de la tabla. */
    public enum Accion {
        CAMBIO_DE_ROL("cambio_de_rol"),
        SUSPENSION_TOTAL("suspension_total"),
        SUSPENSION_ENVIO("suspension_envio"),
        SUSPENSION_LEVANTADA("suspension_levantada"),
        CUENTA_APROBADA("cuenta_aprobada"),
        CUENTA_RECHAZADA("cuenta_rechazada");

        private final String valorPersistido;

        Accion(String valorPersistido) {
            this.valorPersistido = valorPersistido;
        }

        public String valorPersistido() {
            return valorPersistido;
        }

        /** La acción que corresponde a cada grado de suspensión. */
        public static Accion deSuspension(SuspensionCuenta grado) {
            return switch (grado) {
                case TOTAL -> SUSPENSION_TOTAL;
                case ENVIO -> SUSPENSION_ENVIO;
                case NINGUNA -> SUSPENSION_LEVANTADA;
            };
        }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "actor_id", nullable = false)
    private Long actorId;

    @Column(name = "target_user_id", nullable = false)
    private Long targetUserId;

    @Column(nullable = false, length = 40)
    private String action;

    @Column(columnDefinition = "text")
    private String detail;

    protected AccountAuditLogEntity() {
    }

    private AccountAuditLogEntity(Long actorId, Long targetUserId, Accion accion, String detalle) {
        this.actorId = actorId;
        this.targetUserId = targetUserId;
        this.action = accion.valorPersistido();
        this.detail = detalle;
    }

    /**
     * @param actorId quien ejecuta, tomado del token verificado y nunca del
     *                cuerpo de la petición
     */
    public static AccountAuditLogEntity registrar(
            Long actorId, Long targetUserId, Accion accion, String detalle) {
        Objects.requireNonNull(actorId, "actorId");
        Objects.requireNonNull(targetUserId, "targetUserId");
        Objects.requireNonNull(accion, "accion");
        return new AccountAuditLogEntity(
                actorId, targetUserId, accion,
                detalle == null || detalle.isBlank() ? null : detalle.strip());
    }

    public Long getId() {
        return id;
    }

    public Long getActorId() {
        return actorId;
    }

    public Long getTargetUserId() {
        return targetUserId;
    }

    public String getAction() {
        return action;
    }

    public String getDetail() {
        return detail;
    }

    @Override
    public String toString() {
        return "AccountAuditLogEntity{id=" + id + ", actor=" + actorId
                + ", target=" + targetUserId + ", action=" + action + "}";
    }
}
