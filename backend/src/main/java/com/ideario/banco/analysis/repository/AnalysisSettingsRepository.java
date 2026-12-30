package com.ideario.banco.analysis.repository;

import com.ideario.banco.analysis.domain.AnalysisSettingsEntity;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AnalysisSettingsRepository extends JpaRepository<AnalysisSettingsEntity, Long> {

    Optional<AnalysisSettingsEntity> findByFacultyIdIsNull();

    Optional<AnalysisSettingsEntity> findByFacultyId(Long facultyId);
}
