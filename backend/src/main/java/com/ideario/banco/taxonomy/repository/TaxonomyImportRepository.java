package com.ideario.banco.taxonomy.repository;

import com.ideario.banco.taxonomy.domain.TaxonomyImportEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TaxonomyImportRepository extends JpaRepository<TaxonomyImportEntity, Long> {
}
