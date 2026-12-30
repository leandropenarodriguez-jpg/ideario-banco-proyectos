package com.ideario.banco.user.repository;

import com.ideario.banco.user.domain.UserEntity;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<UserEntity, Long> {

    /**
     * El correo se guarda tal cual se registró, pero se compara sin distinguir
     * mayúsculas: de lo contrario el mismo buzón podría registrarse dos veces y
     * RN-001 quedaría sin efecto.
     */
    Optional<UserEntity> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    /**
     * Identificadores de los propietarios del software, para dirigirles los
     * avisos que solo a ellos les tocan.
     *
     * <p>Devuelve identificadores y no entidades: {@code UserEntity} no sale de
     * este módulo (AGENTS.md §3). Solo las cuentas activas, porque avisar a una
     * dada de baja es dejar el aviso sin leer.
     */
    @org.springframework.data.jpa.repository.Query(
            "SELECT u.id FROM UserEntity u WHERE u.superadmin = TRUE AND u.active = TRUE")
    java.util.List<Long> idsDeNivelSuperior();
}
