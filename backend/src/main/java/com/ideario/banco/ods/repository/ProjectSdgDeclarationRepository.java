package com.ideario.banco.ods.repository;

import com.ideario.banco.ods.domain.ProjectSdgDeclarationEntity;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProjectSdgDeclarationRepository
        extends JpaRepository<ProjectSdgDeclarationEntity, Long> {

    Optional<ProjectSdgDeclarationEntity> findByProjectIdAndSupersededAtIsNull(Long projectId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT declaracion FROM ProjectSdgDeclarationEntity declaracion
            WHERE declaracion.projectId = :projectId AND declaracion.supersededAt IS NULL
            """)
    Optional<ProjectSdgDeclarationEntity> bloquearVigente(@Param("projectId") Long projectId);
}
