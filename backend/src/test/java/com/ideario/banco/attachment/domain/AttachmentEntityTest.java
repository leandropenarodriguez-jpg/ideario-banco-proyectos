package com.ideario.banco.attachment.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class AttachmentEntityTest {

    private static final long PROYECTO = 1L;
    private static final long AUTOR = 2L;
    private static final String CLAVE = "6f1c2a90-0000-4000-8000-000000000000";

    private static AttachmentEntity adjuntoDe(long tamano) {
        return AttachmentEntity.registrar(
                PROYECTO, AUTOR, "informe.pdf", CLAVE, "application/pdf", tamano);
    }

    /** RN-006: nada es público hasta que alguien lo decida al publicar. */
    @Test
    void naceVigenteYPrivado() {
        AttachmentEntity adjunto = adjuntoDe(1024);

        assertThat(adjunto.estaVigente()).isTrue();
        assertThat(adjunto.isPublicAccess()).isFalse();
        assertThat(adjunto.esDescargableSinAutenticacion()).isFalse();
    }

    @Test
    void aceptaJustoElTamanoMaximo() {
        assertThat(adjuntoDe(AttachmentEntity.TAMANO_MAXIMO_BYTES).getSize())
                .isEqualTo(AttachmentEntity.TAMANO_MAXIMO_BYTES);
    }

    @Test
    void rechazaUnByteMasDelMaximo() {
        assertThatThrownBy(() -> adjuntoDe(AttachmentEntity.TAMANO_MAXIMO_BYTES + 1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rechazaUnArchivoVacio() {
        assertThatThrownBy(() -> adjuntoDe(0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void exigeNombreYClave() {
        assertThatThrownBy(() -> AttachmentEntity.registrar(
                PROYECTO, AUTOR, "  ", CLAVE, "application/pdf", 10))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> AttachmentEntity.registrar(
                PROYECTO, AUTOR, "informe.pdf", " ", "application/pdf", 10))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void elBorradoLogicoEsIrrepetibleYQuitaLaPublicidad() {
        AttachmentEntity adjunto = adjuntoDe(2048);
        adjunto.eliminarLogicamente(AUTOR);

        assertThat(adjunto.estaVigente()).isFalse();
        assertThat(adjunto.getDeletedBy()).isEqualTo(AUTOR);
        assertThat(adjunto.getDeletedAt()).isNotNull();
        assertThatThrownBy(() -> adjunto.eliminarLogicamente(AUTOR))
                .isInstanceOf(IllegalStateException.class);
    }
}
