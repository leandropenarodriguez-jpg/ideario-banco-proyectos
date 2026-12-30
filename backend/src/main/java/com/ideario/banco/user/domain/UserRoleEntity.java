package com.ideario.banco.user.domain;

import com.ideario.banco.shared.domain.AuditableEntity;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.Objects;

/**
 * Asignación usuario–rol. La fila ES la asignación: no existe ninguna
 * operación de "cambiar rol" — se crea o se elimina la fila completa, siempre
 * desde un servicio de administración. Ningún dato del cliente llega aquí sin
 * pasar por {@link RoleName}, que es un conjunto cerrado (RN-002).
 */
@Entity
@Table(name = "user_roles")
public class UserRoleEntity extends AuditableEntity {

    @EmbeddedId
    private UserRoleId id;

    protected UserRoleEntity() {
    }

    private UserRoleEntity(UserRoleId id) {
        this.id = id;
    }

    public static UserRoleEntity asignar(Long userId, Long roleId) {
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(roleId, "roleId");
        return new UserRoleEntity(new UserRoleId(userId, roleId));
    }

    public UserRoleId getId() {
        return id;
    }
}
