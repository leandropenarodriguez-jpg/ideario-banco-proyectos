package com.ideario.banco.project.repository;

import com.ideario.banco.project.domain.PublicationConsentEntity;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PublicationConsentRepository extends JpaRepository<PublicationConsentEntity, Long> {

    Optional<PublicationConsentEntity> findByProjectId(Long projectId);
}
