package com.ideario.banco.ods.repository;

import com.ideario.banco.ods.domain.ProjectSdgValidationEventEntity;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProjectSdgValidationEventRepository
        extends JpaRepository<ProjectSdgValidationEventEntity, Long> {

    /**
     * Evento aplicable al estado actual, no sencillamente el último. Una
     * validación de una aprobación revertida es auditoría histórica y no puede
     * autorizar la publicación que sigue a otra aprobación automática.
     */
    @Query(value = """
            SELECT evento.event_id AS eventoId,
                   evento.created_at AS fecha,
                   evento.actor_id AS actorId,
                   evento.actor_name AS actorNombre,
                   evento.via
            FROM applicable_sdg_validation_event_read evento
            WHERE evento.declaration_id = :declarationId
              AND evento.human
            ORDER BY evento.created_at DESC, evento.event_id DESC
            LIMIT 1
            """, nativeQuery = true)
    Optional<EventoAplicable> eventoAplicable(@Param("declarationId") Long declarationId);

    interface EventoAplicable {
        Long getEventoId();

        Instant getFecha();

        Long getActorId();

        String getActorNombre();

        String getVia();
    }
}
