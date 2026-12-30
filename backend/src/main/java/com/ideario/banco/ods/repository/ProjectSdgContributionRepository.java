package com.ideario.banco.ods.repository;

import com.ideario.banco.ods.domain.ProjectSdgContributionEntity;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectSdgContributionRepository
        extends JpaRepository<ProjectSdgContributionEntity, Long> {

    List<ProjectSdgContributionEntity> findByDeclarationIdOrderByPrimaryContributionDescIdAsc(
            Long declarationId);

    List<ProjectSdgContributionEntity> findByIdIn(Collection<Long> ids);
}
