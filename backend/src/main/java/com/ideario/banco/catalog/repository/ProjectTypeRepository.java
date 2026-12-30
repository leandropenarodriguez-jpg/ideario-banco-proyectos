package com.ideario.banco.catalog.repository;

import com.ideario.banco.catalog.domain.ProjectTypeEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectTypeRepository extends JpaRepository<ProjectTypeEntity, Long> {

    Page<ProjectTypeEntity> findByActiveTrue(Pageable paginacion);
}
