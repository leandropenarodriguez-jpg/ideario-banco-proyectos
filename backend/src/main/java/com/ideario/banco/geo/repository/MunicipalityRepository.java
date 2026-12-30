package com.ideario.banco.geo.repository;

import com.ideario.banco.geo.domain.MunicipalityEntity;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MunicipalityRepository extends JpaRepository<MunicipalityEntity, Long> {

    List<MunicipalityEntity> findByDaneCodeIn(Collection<String> daneCodes);

    List<MunicipalityEntity> findByDepartmentIdIn(Collection<Long> departmentIds);
}
