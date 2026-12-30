package com.ideario.banco.ods.repository;

import com.ideario.banco.ods.domain.ProjectSdgValidationResultEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectSdgValidationResultRepository
        extends JpaRepository<ProjectSdgValidationResultEntity, Long> {

    List<ProjectSdgValidationResultEntity> findByValidationEventId(Long validationEventId);
}
