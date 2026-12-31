package com.ideario.banco.shared.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ideario.banco.shared.config.StorageProperties;
import com.ideario.banco.shared.error.ResourceNotFoundException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocalAlmacenamientoObjetosTest {

    @TempDir
    Path tempDir;

    @Test
    void guardaLeeYEliminaObjetosEnDiscoLocal() throws Exception {
        StorageProperties props = new StorageProperties(
                "local", tempDir.toString(), null, null, null, null, null, false);
        LocalAlmacenamientoObjetos almacenamiento = new LocalAlmacenamientoObjetos(props);

        byte[] datos = "Informe comunitario Unimagdalena".getBytes(StandardCharsets.UTF_8);
        almacenamiento.guardar("proyectos/2026/adjunto-1.pdf", datos, "application/pdf");

        assertThat(almacenamiento.existe("proyectos/2026/adjunto-1.pdf")).isTrue();
        try (InputStream flujo = almacenamiento.abrir("proyectos/2026/adjunto-1.pdf")) {
            assertThat(flujo.readAllBytes()).isEqualTo(datos);
        }

        almacenamiento.eliminar("proyectos/2026/adjunto-1.pdf");
        assertThat(almacenamiento.existe("proyectos/2026/adjunto-1.pdf")).isFalse();
    }

    @Test
    void rechazaClavesConSaltoDeDirectorio() {
        StorageProperties props = new StorageProperties(
                "local", tempDir.toString(), null, null, null, null, null, false);
        LocalAlmacenamientoObjetos almacenamiento = new LocalAlmacenamientoObjetos(props);

        assertThatThrownBy(() -> almacenamiento.guardar("../secreto.txt", new byte[] {1}, "text/plain"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void respondeNoEncontradoSiElArchivoNoExiste() {
        StorageProperties props = new StorageProperties(
                "local", tempDir.toString(), null, null, null, null, null, false);
        LocalAlmacenamientoObjetos almacenamiento = new LocalAlmacenamientoObjetos(props);

        assertThatThrownBy(() -> almacenamiento.abrir("inexistente.pdf"))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
