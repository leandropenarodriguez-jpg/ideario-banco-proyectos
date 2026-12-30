package com.ideario.banco.notification.repository;

import com.ideario.banco.notification.domain.UserNotificationEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserNotificationRepository extends JpaRepository<UserNotificationEntity, Long> {

    /**
     * El destinatario va <strong>en la consulta</strong>, no se filtra después:
     * traer la fila ajena y descartarla en memoria convierte cualquier despiste
     * posterior en una fuga, y hace que «no es tuya» y «no existe» dejen de ser
     * indistinguibles desde fuera.
     */
    Optional<UserNotificationEntity> findByIdAndRecipientId(Long id, Long recipientId);

    /** Lo que pide la campana en cada carga; el índice parcial la resuelve. */
    long countByRecipientIdAndReadAtIsNull(Long recipientId);

    /**
     * Proyectos que llevan parados más del plazo y de los que <strong>todavía no
     * se avisó</strong>.
     *
     * <p>El «todavía no» va en la consulta y no en un filtro posterior: la tarea
     * corre a diario, y sin esto repetiría el mismo aviso cada mañana mientras el
     * proyecto siguiera parado. Un aviso que se repite solo es la forma más
     * rápida de que se deje de mirar la campana.
     *
     * <p>La antigüedad se cuenta desde el <em>primer envío</em>, igual que la
     * bandeja: tomar un proyecto para revisar no reinicia la espera del autor.
     */
    @Query(value = """
            SELECT proyecto.id
            FROM projects proyecto
            JOIN LATERAL (
                SELECT MIN(historial.created_at) AS enviado_el
                FROM project_status_history historial
                WHERE historial.project_id = proyecto.id
                  AND historial.new_status = 'enviado'
            ) envio ON TRUE
            WHERE proyecto.status IN ('enviado', 'en_revision')
              AND envio.enviado_el < :limite
              AND NOT EXISTS (
                  SELECT 1 FROM user_notifications aviso
                  WHERE aviso.project_id = proyecto.id
                    AND aviso.type = 'espera_excesiva'
              )
            ORDER BY envio.enviado_el
            """, nativeQuery = true)
    List<Long> idsParadosDesdeAntesDe(@Param("limite") java.time.Instant limite);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            DELETE FROM UserNotificationEntity notificacion
             WHERE notificacion.id = :notificacionId
               AND notificacion.recipientId = :destinatarioId
            """)
    int eliminarPropia(
            @Param("notificacionId") Long notificacionId,
            @Param("destinatarioId") Long destinatarioId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            DELETE FROM UserNotificationEntity notificacion
             WHERE notificacion.recipientId = :destinatarioId
            """)
    int eliminarTodasPropias(@Param("destinatarioId") Long destinatarioId);
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE UserNotificationEntity notificacion
               SET notificacion.readAt = CURRENT_TIMESTAMP
             WHERE notificacion.recipientId = :destinatarioId AND notificacion.readAt IS NULL
            """)
    int marcarTodasComoLeidas(@Param("destinatarioId") Long destinatarioId);
}
