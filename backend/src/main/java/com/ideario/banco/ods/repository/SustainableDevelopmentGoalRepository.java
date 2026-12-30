package com.ideario.banco.ods.repository;

import com.ideario.banco.ods.domain.SustainableDevelopmentGoalEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SustainableDevelopmentGoalRepository
        extends JpaRepository<SustainableDevelopmentGoalEntity, Short> {

    List<SustainableDevelopmentGoalEntity> findAllByOrderByNumberAsc();
}
