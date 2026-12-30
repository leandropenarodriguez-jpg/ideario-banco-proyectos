package com.ideario.banco.attachment.repository;

import com.ideario.banco.attachment.domain.AttachmentEntity;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AttachmentRepository extends JpaRepository<AttachmentEntity, Long> {

    /** Solo los vigentes: un adjunto eliminado lógicamente ya no se lista ni se sirve. */
    List<AttachmentEntity> findByProjectIdAndDeletedAtIsNullOrderByIdAsc(Long projectId);

    boolean existsByProjectIdAndDeletedAtIsNull(Long projectId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT adjunto FROM AttachmentEntity adjunto
            WHERE adjunto.id = :id AND adjunto.deletedAt IS NULL
            """)
    Optional<AttachmentEntity> bloquearVigente(@Param("id") Long id);
}
