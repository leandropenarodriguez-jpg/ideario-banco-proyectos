package com.ideario.banco.analysis.repository;

import com.ideario.banco.analysis.domain.AttachmentExtractedTextEntity;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AttachmentExtractedTextRepository
        extends JpaRepository<AttachmentExtractedTextEntity, Long> {

    Optional<AttachmentExtractedTextEntity> findByAttachmentId(Long attachmentId);
}
