package com.ideario.banco.user.repository;

import com.ideario.banco.user.domain.RoleEntity;
import com.ideario.banco.user.domain.RoleName;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoleRepository extends JpaRepository<RoleEntity, Long> {

    Optional<RoleEntity> findByName(RoleName name);
}
