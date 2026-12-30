package com.ideario.banco.geo.repository;

import com.ideario.banco.geo.domain.DepartmentEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Catálogo de departamentos. Ocho filas hoy; se leen enteras. */
public interface DepartmentRepository extends JpaRepository<DepartmentEntity, Long> {

    List<DepartmentEntity> findAllByOrderByNameAsc();
}
