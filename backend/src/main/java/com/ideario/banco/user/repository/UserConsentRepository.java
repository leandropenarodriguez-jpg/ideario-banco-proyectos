package com.ideario.banco.user.repository;

import com.ideario.banco.user.domain.UserConsentEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserConsentRepository extends JpaRepository<UserConsentEntity, Long> {

    List<UserConsentEntity> findByUserId(Long userId);
}
