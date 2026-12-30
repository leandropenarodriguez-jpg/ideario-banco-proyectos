package com.ideario.banco.geo.repository;

import com.ideario.banco.geo.domain.RegionEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Catálogo de regiones. Seis filas: se leen enteras y sin paginar. */
public interface RegionRepository extends JpaRepository<RegionEntity, Long> {

    List<RegionEntity> findAllByOrderByDisplayOrderAsc();
}
