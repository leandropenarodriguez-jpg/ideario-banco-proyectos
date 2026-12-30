package com.ideario.banco.project.repository;

import com.ideario.banco.project.domain.ProjectAuthorEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectAuthorRepository extends JpaRepository<ProjectAuthorEntity, Long> {

    Optional<ProjectAuthorEntity> findByProjectIdAndPrincipalTrue(Long projectId);

    List<ProjectAuthorEntity> findByProjectIdOrderByPrincipalDescIdAsc(Long projectId);
}
