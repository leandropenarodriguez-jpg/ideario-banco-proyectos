package com.ideario.banco.analysis.domain;

import com.ideario.banco.shared.domain.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.Objects;

/**
 * Texto ya extraído de un adjunto.
 *
 * <p>Existe para que reanalizar no vuelva a procesar los documentos: la
 * extracción es la parte cara y la que toca contenido hostil, así que se paga
 * una vez por adjunto.
 *
 * <p>Un adjunto que no se pudo analizar también se guarda, con su motivo. Si no
 * se guardara, cada reanálisis volvería a intentar leer el mismo escaneo o el
 * mismo archivo dañado.
 */
@Entity
@Table(name = "attachment_extracted_text")
public class AttachmentExtractedTextEntity extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "attachment_id", nullable = false)
    private Long attachmentId;

    @Column(name = "extracted_text", columnDefinition = "text")
    private String extractedText;

    @Column(nullable = false)
    private boolean analyzable;

    @Column(name = "skip_reason", length = 120)
    private String skipReason;

    @Column(name = "character_count", nullable = false)
    private int characterCount;

    protected AttachmentExtractedTextEntity() {
    }

    private AttachmentExtractedTextEntity(
            Long attachmentId, String extractedText, boolean analyzable, String skipReason) {
        this.attachmentId = attachmentId;
        this.extractedText = extractedText;
        this.analyzable = analyzable;
        this.skipReason = skipReason;
        this.characterCount = extractedText == null ? 0 : extractedText.length();
    }

    public static AttachmentExtractedTextEntity conTexto(Long attachmentId, String texto) {
        Objects.requireNonNull(attachmentId, "attachmentId");
        return new AttachmentExtractedTextEntity(attachmentId, texto, true, null);
    }

    /** El motivo se recorta al ancho de la columna; es una explicación, no un dato. */
    public static AttachmentExtractedTextEntity noAnalizable(Long attachmentId, String motivo) {
        Objects.requireNonNull(attachmentId, "attachmentId");
        String recortado = motivo == null ? "Sin motivo registrado"
                : motivo.substring(0, Math.min(120, motivo.length()));
        return new AttachmentExtractedTextEntity(attachmentId, null, false, recortado);
    }

    public Long getId() {
        return id;
    }

    public Long getAttachmentId() {
        return attachmentId;
    }

    public String getExtractedText() {
        return extractedText;
    }

    public boolean isAnalyzable() {
        return analyzable;
    }

    public String getSkipReason() {
        return skipReason;
    }

    public int getCharacterCount() {
        return characterCount;
    }

    /** Sin el texto: es dato del usuario y esto acaba en trazas. */
    @Override
    public String toString() {
        return "AttachmentExtractedTextEntity{attachmentId=" + attachmentId
                + ", analyzable=" + analyzable + ", caracteres=" + characterCount + "}";
    }
}
