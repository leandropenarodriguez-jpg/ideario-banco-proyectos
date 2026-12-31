package com.ideario.banco.attachment.service;

import com.ideario.banco.attachment.domain.AttachmentEntity;
import com.ideario.banco.attachment.repository.AttachmentRepository;
import com.ideario.banco.project.service.ProyectoService;
import com.ideario.banco.shared.error.BusinessRuleViolationException;
import com.ideario.banco.shared.error.ResourceNotFoundException;
import com.ideario.banco.shared.storage.AlmacenamientoObjetos;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Paths;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

/**
 * Documentos adjuntos de un proyecto (UC-02 paso 2, RF-017 a RF-019).
 *
 * <p>Cada control tiene su motivo: el tipo se verifica por los bytes porque la
 * extensión la elige el atacante; la clave del objeto es aleatoria porque el
 * nombre del usuario acabaría en una ruta; y la descarga se sirve siempre
 * autenticada porque una URL firmada que se filtra evade el control de
 * propiedad.
 */
@Service
public class AdjuntoService {

    /** Extensión canónica de cada tipo verificado, para el nombre de descarga. */
    private static final Map<String, String> EXTENSION_POR_TIPO = Map.of(
            "application/pdf", "pdf",
            "image/png", "png",
            "image/jpeg", "jpg",
            "application/msword", "doc",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "docx",
            "application/vnd.ms-excel", "xls",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "xlsx",
            "application/vnd.ms-powerpoint", "ppt",
            "application/vnd.openxmlformats-officedocument.presentationml.presentation", "pptx");

    private final AttachmentRepository attachmentRepository;
    private final ProyectoService proyectoService;
    private final AlmacenamientoObjetos almacenamiento;

    public AdjuntoService(
            AttachmentRepository attachmentRepository,
            ProyectoService proyectoService,
            AlmacenamientoObjetos almacenamiento) {
        this.attachmentRepository = attachmentRepository;
        this.proyectoService = proyectoService;
        this.almacenamiento = almacenamiento;
    }

    /**
     * RN-004: solo se adjunta a un proyecto que el autor todavía puede editar.
     *
     * <p>El binario se escribe antes que la fila para no registrar un adjunto
     * cuyo objeto no exista. El riesgo inverso —objeto sin fila si la
     * transacción falla— se compensa borrándolo al terminar en rollback, que es
     * el único momento en que se sabe con certeza que la fila no quedó.
     */
    @Transactional
    public AttachmentEntity subir(Long proyectoId, Long autorId, MultipartFile archivo) {
        proyectoService.bloquearParaEdicion(proyectoId, autorId);
        if (archivo == null || archivo.isEmpty()) {
            throw new BusinessRuleViolationException("El archivo llegó vacío");
        }
        if (archivo.getSize() > AttachmentEntity.TAMANO_MAXIMO_BYTES) {
            throw new BusinessRuleViolationException(
                    "El archivo supera el tamaño máximo permitido de 20 MB");
        }

        byte[] contenido = leer(archivo);
        String tipoReal = DetectorDeTipoReal.detectar(contenido).orElseThrow(
                () -> new BusinessRuleViolationException(
                        "El archivo no es de un tipo permitido. Se admiten PDF, Word (DOC/DOCX), Excel (XLS/XLSX), PowerPoint (PPT/PPTX) e imágenes JPG/PNG"));

        String clave = UUID.randomUUID().toString();
        almacenamiento.guardar(clave, contenido, tipoReal);
        programarBorradoSiFalla(clave);

        return attachmentRepository.save(AttachmentEntity.registrar(
                proyectoId, autorId, sanearNombre(archivo.getOriginalFilename()),
                clave, tipoReal, contenido.length));
    }

    @Transactional
    public List<AttachmentEntity> listar(Long proyectoId, Long usuarioId) {
        proyectoService.exigirAcceso(proyectoId, usuarioId);
        return attachmentRepository.findByProjectIdAndDeletedAtIsNullOrderByIdAsc(proyectoId);
    }

    /**
     * Descarga autenticada: la propiedad se vuelve a verificar en cada petición
     * contra el proyecto al que pertenece el adjunto, no contra quien lo subió.
     */
    @Transactional
    public AdjuntoDescargable descargar(Long adjuntoId, Long usuarioId) {
        AttachmentEntity adjunto = vigente(adjuntoId);
        proyectoService.exigirAcceso(adjunto.getProjectId(), usuarioId);
        return new AdjuntoDescargable(
                almacenamiento.abrir(adjunto.getStoredName()),
                nombreDeDescarga(adjunto),
                adjunto.getContentType(),
                adjunto.getSize());
    }

    /**
     * Abre el contenido sin comprobar propiedad, para quien ya autorizó por otra
     * vía.
     *
     * <p>Lo usa el repositorio público, que decide la visibilidad en su propia
     * consulta —adjunto público, vivo y de un proyecto publicado con
     * consentimiento— y no tiene ninguna sesión contra la que verificar nada.
     * <strong>No llamar desde un camino autenticado</strong>: ahí la propiedad
     * sí tiene que comprobarse, y para eso está {@link #descargar}.
     */
    @Transactional(readOnly = true)
    public AdjuntoDescargable descargarSinComprobarPropiedad(Long adjuntoId) {
        AttachmentEntity adjunto = vigente(adjuntoId);
        return new AdjuntoDescargable(
                almacenamiento.abrir(adjunto.getStoredName()),
                nombreDeDescarga(adjunto),
                adjunto.getContentType(),
                adjunto.getSize());
    }

    /** RN-007: el metadato se marca como borrado y el objeto se conserva. */
    @Transactional
    public void eliminar(Long adjuntoId, Long autorId) {
        AttachmentEntity identificado = vigente(adjuntoId);
        proyectoService.bloquearParaEdicion(identificado.getProjectId(), autorId);
        AttachmentEntity adjunto = attachmentRepository.bloquearVigente(adjuntoId)
                .orElseThrow(() -> new ResourceNotFoundException("El adjunto no existe"));
        adjunto.eliminarLogicamente(autorId);
    }

    /**
     * Autoriza la exposición pública de un archivo sin publicarlo todavía.
     * Solo se decide mientras la ficha es editable, para que el revisor conozca
     * exactamente qué documentos acompañarán al proyecto en el repositorio.
     */
    @Transactional
    public AttachmentEntity cambiarVisibilidad(
            Long adjuntoId, Long autorId, boolean publico) {
        AttachmentEntity identificado = vigente(adjuntoId);
        proyectoService.bloquearParaEdicion(identificado.getProjectId(), autorId);
        AttachmentEntity adjunto = attachmentRepository.bloquearVigente(adjuntoId)
                .orElseThrow(() -> new ResourceNotFoundException("El adjunto no existe"));
        adjunto.cambiarAccesoPublico(publico);
        return adjunto;
    }

    private AttachmentEntity vigente(Long adjuntoId) {
        return attachmentRepository.findById(adjuntoId)
                .filter(AttachmentEntity::estaVigente)
                .orElseThrow(() -> new ResourceNotFoundException("El adjunto no existe"));
    }

    private void programarBorradoSiFalla(String clave) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int estado) {
                if (estado == STATUS_ROLLED_BACK) {
                    almacenamiento.eliminar(clave);
                }
            }
        });
    }

    private static byte[] leer(MultipartFile archivo) {
        try {
            return archivo.getBytes();
        } catch (IOException fallo) {
            throw new UncheckedIOException(fallo);
        }
    }

    /**
     * El nombre original es dato del usuario y solo se conserva para mostrarlo:
     * se le quita cualquier ruta para que no pueda escaparse de un directorio al
     * guardarlo un cliente, y los caracteres de control que romperían la
     * cabecera de la descarga.
     */
    private static String sanearNombre(String nombreOriginal) {
        if (nombreOriginal == null || nombreOriginal.isBlank()) {
            return "documento";
        }
        String soloNombre = Paths.get(nombreOriginal.replace('\\', '/')).getFileName().toString();
        String limpio = soloNombre.replaceAll("[\\p{Cntrl}\"\\\\/]", "").strip();
        if (limpio.isBlank() || ".".equals(limpio) || "..".equals(limpio)) {
            return "documento";
        }
        return limpio.length() > 255 ? limpio.substring(0, 255) : limpio;
    }

    /**
     * La extensión sale del tipo <em>verificado</em>, no de la que escribió el
     * usuario: así un `.exe` renombrado nunca se devuelve con su extensión
     * original aunque se hubiera colado.
     */
    private static String nombreDeDescarga(AttachmentEntity adjunto) {
        String extension = EXTENSION_POR_TIPO.get(adjunto.getContentType());
        String nombre = adjunto.getOriginalName();
        if (extension == null) {
            return nombre;
        }
        return nombre.toLowerCase(Locale.ROOT).endsWith("." + extension)
                ? nombre
                : nombre + "." + extension;
    }
}
