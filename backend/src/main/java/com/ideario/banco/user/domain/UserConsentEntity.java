package com.ideario.banco.user.domain;

import com.ideario.banco.shared.domain.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;

/**
 * Evidencia de un consentimiento otorgado al crear la cuenta (Ley 1581 de 2012,
 * Planeación §19.7).
 *
 * <p>Es inmutable y guarda la <em>versión del texto</em> que el usuario vio:
 * sin ella la evidencia no prueba nada, porque el texto puede cambiar después.
 * Retirar un consentimiento sería otra fila, nunca borrar esta.
 */
@Entity
@Table(name = "user_consents")
public class UserConsentEntity extends AuditableEntity {

    /** Tipos admitidos, espejo del CHECK de la tabla. */
    public enum Tipo {
        TERMINOS("terminos"),
        TRATAMIENTO_DATOS("tratamiento_datos");

        private final String valorPersistido;

        Tipo(String valorPersistido) {
            this.valorPersistido = valorPersistido;
        }

        public String valorPersistido() {
            return valorPersistido;
        }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, length = 40)
    private String type;

    @Column(nullable = false)
    private boolean accepted;

    @Column(name = "consent_version", nullable = false, length = 64)
    private String consentVersion;

    @Column(name = "accepted_at", nullable = false)
    private Instant acceptedAt;

    protected UserConsentEntity() {
    }

    private UserConsentEntity(Long userId, Tipo tipo, String consentVersion, Instant acceptedAt) {
        this.userId = userId;
        this.type = tipo.valorPersistido();
        this.accepted = true;
        this.consentVersion = consentVersion;
        this.acceptedAt = acceptedAt;
    }

    /**
     * Solo se registra la aceptación: un consentimiento no otorgado no es una
     * fila con {@code accepted = false}, es la ausencia de fila. Guardar el
     * rechazo invitaría a interpretarlo como evidencia de algo.
     */
    public static UserConsentEntity otorgar(Long userId, Tipo tipo, String consentVersion) {
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(tipo, "tipo");
        if (consentVersion == null || consentVersion.isBlank()) {
            throw new IllegalArgumentException("El consentimiento exige la versión del texto aceptado");
        }
        return new UserConsentEntity(userId, tipo, consentVersion.strip(), Instant.now());
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public String getType() {
        return type;
    }

    public boolean isAccepted() {
        return accepted;
    }

    public String getConsentVersion() {
        return consentVersion;
    }

    public Instant getAcceptedAt() {
        return acceptedAt;
    }

    @Override
    public String toString() {
        return "UserConsentEntity{id=" + id + ", userId=" + userId
                + ", type=" + type + ", version=" + consentVersion + "}";
    }
}
