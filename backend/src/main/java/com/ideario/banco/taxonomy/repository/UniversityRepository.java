package com.ideario.banco.taxonomy.repository;

import com.ideario.banco.taxonomy.domain.UniversityEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UniversityRepository extends JpaRepository<UniversityEntity, Long> {

    Page<UniversityEntity> findByActiveTrue(Pageable pageable);
}
