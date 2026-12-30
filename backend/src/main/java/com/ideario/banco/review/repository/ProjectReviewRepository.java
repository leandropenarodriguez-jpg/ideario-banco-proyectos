package com.ideario.banco.review.repository;

import com.ideario.banco.review.domain.ProjectReviewEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectReviewRepository extends JpaRepository<ProjectReviewEntity, Long> {

    List<ProjectReviewEntity> findByProjectIdOrderByReviewedAtAsc(Long projectId);

    /** La decisión vigente: la última tomada, que es la que una reversión deshace. */
    Optional<ProjectReviewEntity> findFirstByProjectIdOrderByIdDesc(Long projectId);
}
