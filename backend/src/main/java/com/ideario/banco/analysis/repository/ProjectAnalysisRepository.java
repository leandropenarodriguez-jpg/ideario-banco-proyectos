package com.ideario.banco.analysis.repository;

import com.ideario.banco.analysis.domain.EstadoDelAnalisis;
import com.ideario.banco.analysis.domain.ProjectAnalysisEntity;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProjectAnalysisRepository extends JpaRepository<ProjectAnalysisEntity, Long> {

    /** El análisis vigente de un proyecto: el último lanzado. */
    Optional<ProjectAnalysisEntity> findFirstByProjectIdOrderByIdDesc(Long projectId);

    List<ProjectAnalysisEntity> findByProjectIdOrderByIdDesc(Long projectId);

    /**
     * Los análisis que llevan demasiado sin dar señales de vida.
     *
     * <p>El filtro va en la consulta y no en memoria porque esta tabla solo
     * crece: traerlos todos para descartar los vivos convertiría una tarea
     * periódica barata en un recorrido completo. Hay un índice parcial
     * (`idx_project_analyses_colgados`) que sirve exactamente a esta forma.
     *
     * <p><strong>Incluye los que no tienen latido.</strong> Son los que arrancaron
     * antes de que existieran estas columnas, o los que murieron entre el
     * arranque y el primer avance; dejarlos fuera condenaría justo a los que peor
     * lo pasaron.
     */
    @Query("""
            SELECT a FROM ProjectAnalysisEntity a
            WHERE a.status = :estado
              AND (a.lastHeartbeatAt IS NULL OR a.lastHeartbeatAt < :limite)
            """)
    List<ProjectAnalysisEntity> colgadosDesdeAntesDe(
            @Param("estado") EstadoDelAnalisis estado, @Param("limite") Instant limite);

    @Query("""
            SELECT a FROM ProjectAnalysisEntity a
            WHERE a.status = :estado
              AND a.createdAt < :limite
            """)
    List<ProjectAnalysisEntity> pendientesDesdeAntesDe(
            @Param("estado") EstadoDelAnalisis estado, @Param("limite") Instant limite);
}
