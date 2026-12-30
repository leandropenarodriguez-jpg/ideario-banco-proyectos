package com.ideario.banco.attachment.service;

import com.ideario.banco.attachment.repository.AttachmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Frontera escalar de lectura para no exportar repositorios ni entidades del módulo. */
@Service
public class ConsultaDeAdjuntosService {

    private final AttachmentRepository attachmentRepository;

    public ConsultaDeAdjuntosService(AttachmentRepository attachmentRepository) {
        this.attachmentRepository = attachmentRepository;
    }

    @Transactional(readOnly = true)
    public boolean tieneVigentes(Long proyectoId) {
        return attachmentRepository.existsByProjectIdAndDeletedAtIsNull(proyectoId);
    }
}
