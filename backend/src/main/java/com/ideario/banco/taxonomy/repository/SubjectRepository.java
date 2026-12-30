package com.ideario.banco.taxonomy.repository;

import com.ideario.banco.taxonomy.domain.SubjectEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubjectRepository extends JpaRepository<SubjectEntity, Long> {

    Page<SubjectEntity> findByFacultyId(Long facultyId, Pageable pageable);

    Page<SubjectEntity> findByFacultyIdAndActiveTrue(Long facultyId, Pageable pageable);
}
