package com.ideario.banco.project.repository;

import com.ideario.banco.project.domain.ProjectStatus;
import com.ideario.banco.project.domain.ProjectStatusHistoryEntity;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProjectStatusHistoryRepository extends JpaRepository<ProjectStatusHistoryEntity, Long> {

    /**
     * Fecha del primer envío, que es lo que el panel muestra como «recibido».
     *
     * <p>Se deriva del historial en vez de guardarse en una columna propia: el
     * historial es de solo añadir, así que el mínimo no cambia por más que el
     * autor reenvíe, y no aparece una segunda fuente de verdad que pueda quedar
     * desincronizada de la que ya usa el resumen del panel.
     */
    @Query("""
            SELECT MIN(historial.createdAt)
            FROM ProjectStatusHistoryEntity historial
            WHERE historial.projectId = :proyectoId
              AND historial.newStatus = :enviado
            """)
    Optional<Instant> primerEnvio(
            @Param("proyectoId") Long proyectoId, @Param("enviado") ProjectStatus enviado);

    long countByProjectId(Long proyectoId);
}
