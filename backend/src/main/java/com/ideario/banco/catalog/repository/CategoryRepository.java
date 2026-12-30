package com.ideario.banco.catalog.repository;

import com.ideario.banco.catalog.domain.CategoryEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository extends JpaRepository<CategoryEntity, Long> {

    Page<CategoryEntity> findByActiveTrue(Pageable paginacion);
}
