package com.ideario.banco.review.repository;

import com.ideario.banco.review.domain.ProjectObservationEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectObservationRepository extends JpaRepository<ProjectObservationEntity, Long> {

    /**
     * En orden de creación: la conversación entre administrador y autor se lee
     * de arriba abajo. No hay método de borrado ni de edición a propósito
     * (RN-008): una observación es evidencia del proceso.
     */
    List<ProjectObservationEntity> findByProjectIdOrderByCreatedAtAsc(Long projectId);
}
