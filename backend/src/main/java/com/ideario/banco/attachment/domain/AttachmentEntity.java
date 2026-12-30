package com.ideario.banco.attachment.domain;

import com.ideario.banco.shared.domain.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "attachments")
public class AttachmentEntity extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "uploaded_by", nullable = false)
    private Long uploadedBy;

    @Column(name = "original_name", nullable = false, length = 255)
    private String originalName;

    /** Clave aleatoria del objeto en el almacenamiento; nunca el nombre del usuario. */
    @Column(name = "stored_name", nullable = false, unique = true, length = 255)
    private String storedName;

    @Column(name = "content_type", nullable = false, length = 100)
    private String contentType;

    @Column(nullable = false)
    private long size;

    @Column(name = "is_public", nullable = false)
    private boolean publicAccess;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Column(name = "deleted_by")
    private Long deletedBy;

    /** RN-009 / ficha §7.2-E: tope por archivo, espejo del CHECK de la tabla. */
    public static final long TAMANO_MAXIMO_BYTES = 20L * 1024 * 1024;

    protected AttachmentEntity() {
    }

    private AttachmentEntity(
            Long projectId, Long uploadedBy, String originalName,
            String storedName, String contentType, long size) {
        this.projectId = projectId;
        this.uploadedBy = uploadedBy;
        this.originalName = originalName;
        this.storedName = storedName;
        this.contentType = contentType;
        this.size = size;
        this.publicAccess = false;
    }

    /**
     * Registra el metadato de un objeto ya escrito en el almacenamiento.
     *
     * <p>Nace privado (RN-006): un adjunto solo se expone cuando el proyecto se
     * publica y alguien decide qué documento es público. {@code contentType} es
     * el tipo <em>verificado</em> por el servicio a partir de los bytes, nunca el
     * que declaró el cliente.
     *
     * @param storedName clave interna aleatoria del objeto; jamás el nombre del usuario
     */
    public static AttachmentEntity registrar(
            Long projectId, Long uploadedBy, String originalName,
            String storedName, String contentType, long size) {

        Objects.requireNonNull(projectId, "projectId");
        Objects.requireNonNull(uploadedBy, "uploadedBy");
        if (size <= 0 || size > TAMANO_MAXIMO_BYTES) {
            throw new IllegalArgumentException(
                    "El adjunto debe pesar entre 1 byte y " + TAMANO_MAXIMO_BYTES + " bytes");
        }
        return new AttachmentEntity(
                projectId,
                uploadedBy,
                textoObligatorio(originalName, "El adjunto exige un nombre original"),
                textoObligatorio(storedName, "El adjunto exige una clave de almacenamiento"),
                textoObligatorio(contentType, "El adjunto exige un tipo de contenido"),
                size);
    }

    private static String textoObligatorio(String valor, String mensaje) {
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException(mensaje);
        }
        return valor.strip();
    }

    /** RN-007: el metadato se marca como eliminado; el objeto se conserva. */
    public void eliminarLogicamente(Long usuarioId) {
        if (deletedAt != null) {
            throw new IllegalStateException("El adjunto ya estaba eliminado");
        }
        this.deletedBy = Objects.requireNonNull(usuarioId, "usuarioId");
        this.deletedAt = Instant.now();
        this.publicAccess = false;
    }

    /** Decide si el archivo acompañará a la ficha cuando el proyecto se publique. */
    public void cambiarAccesoPublico(boolean publico) {
        if (!estaVigente()) {
            throw new IllegalStateException("Un adjunto eliminado no puede cambiar su visibilidad");
        }
        this.publicAccess = publico;
    }

    public boolean estaVigente() {
        return deletedAt == null;
    }

    /** RN-006: solo un adjunto vigente y autorizado se sirve sin autenticación. */
    public boolean esDescargableSinAutenticacion() {
        return estaVigente() && publicAccess;
    }

    public Long getId() {
        return id;
    }

    public Long getProjectId() {
        return projectId;
    }

    public Long getUploadedBy() {
        return uploadedBy;
    }

    public String getOriginalName() {
        return originalName;
    }

    public String getStoredName() {
        return storedName;
    }

    public String getContentType() {
        return contentType;
    }

    public long getSize() {
        return size;
    }

    public boolean isPublicAccess() {
        return publicAccess;
    }

    public Instant getDeletedAt() {
        return deletedAt;
    }

    public Long getDeletedBy() {
        return deletedBy;
    }

    @Override
    public String toString() {
        return "AttachmentEntity{id=" + id + ", projectId=" + projectId + ", vigente=" + estaVigente() + "}";
    }
}
