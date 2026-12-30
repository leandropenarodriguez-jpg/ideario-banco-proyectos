package com.ideario.banco.taxonomy.repository;

import com.ideario.banco.taxonomy.domain.FacultyEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FacultyRepository extends JpaRepository<FacultyEntity, Long> {

    Page<FacultyEntity> findByUniversityId(Long universityId, Pageable pageable);

    Page<FacultyEntity> findByUniversityIdAndActiveTrue(Long universityId, Pageable pageable);
}
