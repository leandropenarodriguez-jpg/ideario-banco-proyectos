package com.ideario.banco.attachment.api;

import com.ideario.banco.attachment.domain.AttachmentEntity;
import java.time.Instant;

/**
 * Metadato del adjunto. {@code storedName} no sale nunca: es la clave interna
 * del objeto y publicarla invitaría a intentar alcanzarlo por otra vía.
 */
public record AdjuntoResponse(
        Long id,
        String nombre,
        String tipo,
        long tamano,
        boolean publico,
        Instant subidoEl) {

    public static AdjuntoResponse de(AttachmentEntity adjunto) {
        return new AdjuntoResponse(
                adjunto.getId(),
                adjunto.getOriginalName(),
                adjunto.getContentType(),
                adjunto.getSize(),
                adjunto.isPublicAccess(),
                adjunto.getCreatedAt());
    }
}
