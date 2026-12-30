package com.ideario.banco.auth.domain;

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
 * Sesión revocable de un usuario.
 *
 * <p>Solo se guarda el SHA-256 del token, nunca el token: quien obtenga acceso
 * de lectura a la tabla no puede suplantar a nadie. La rotación se modela
 * revocando la fila anterior y creando una nueva.
 */
@Entity
@Table(name = "refresh_tokens")
public class RefreshTokenEntity extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "token_hash", nullable = false, unique = true, length = 64)
    private String tokenHash;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    protected RefreshTokenEntity() {
    }

    private RefreshTokenEntity(Long userId, String tokenHash, Instant expiresAt) {
        this.userId = userId;
        this.tokenHash = tokenHash;
        this.expiresAt = expiresAt;
    }

    public static RefreshTokenEntity emitir(Long userId, String tokenHash, Instant expiresAt) {
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(expiresAt, "expiresAt");
        if (tokenHash == null || tokenHash.length() != 64) {
            throw new IllegalArgumentException("El token de refresco se guarda como SHA-256 en hexadecimal");
        }
        return new RefreshTokenEntity(userId, tokenHash, expiresAt);
    }

    public void revocar(Instant momento) {
        if (revokedAt == null) {
            this.revokedAt = Objects.requireNonNull(momento, "momento");
        }
    }

    public boolean estaVigente(Instant ahora) {
        return revokedAt == null && ahora.isBefore(expiresAt);
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getRevokedAt() {
        return revokedAt;
    }

    /** Sin el hash: esta representación acaba en logs y trazas. */
    @Override
    public String toString() {
        return "RefreshTokenEntity{id=" + id + ", userId=" + userId + ", revocado=" + (revokedAt != null) + "}";
    }
}
