package com.ideario.banco.shared.storage;

import com.ideario.banco.shared.config.StorageProperties;
import com.ideario.banco.shared.error.ResourceNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Almacenamiento local en disco para entornos que operan sin contenedor S3/MinIO.
 *
 * <p>Activa cuando {@code app.storage.mode=local} (valor por defecto del perfil
 * {@code local}). Protege contra saltos de ruta comprobando que toda clave
 * resuelva estrictamente dentro del directorio raiz configurado.
 */
@Component
@ConditionalOnProperty(name = "app.storage.mode", havingValue = "local")
public class LocalAlmacenamientoObjetos implements AlmacenamientoObjetos {

    private final Path raiz;

    public LocalAlmacenamientoObjetos(StorageProperties propiedades) {
        String directorio = propiedades.localDir();
        if (directorio == null || directorio.isBlank()) {
            directorio = "./uploads";
        }
        this.raiz = Path.of(directorio).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.raiz);
        } catch (IOException error) {
            throw new UncheckedIOException(
                    "No se pudo inicializar el directorio local de almacenamiento: " + this.raiz, error);
        }
    }

    @Override
    public void guardar(String clave, byte[] contenido, String contentType) {
        Path destino = resolver(clave);
        try {
            Path padre = destino.getParent();
            if (padre != null) {
                Files.createDirectories(padre);
            }
            Files.write(
                    destino,
                    contenido,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.TRUNCATE_EXISTING,
                    StandardOpenOption.WRITE);
        } catch (IOException error) {
            throw new UncheckedIOException("No se pudo guardar el archivo local: " + clave, error);
        }
    }

    @Override
    public boolean existe(String clave) {
        return Files.isRegularFile(resolver(clave));
    }

    @Override
    public InputStream abrir(String clave) {
        Path destino = resolver(clave);
        if (!Files.isRegularFile(destino)) {
            throw new ResourceNotFoundException("El archivo solicitado no está disponible en el almacenamiento");
        }
        try {
            return Files.newInputStream(destino);
        } catch (IOException error) {
            throw new UncheckedIOException("No se pudo leer el archivo local: " + clave, error);
        }
    }

    @Override
    public void eliminar(String clave) {
        try {
            Files.deleteIfExists(resolver(clave));
        } catch (IOException error) {
            throw new UncheckedIOException("No se pudo eliminar el archivo local: " + clave, error);
        }
    }

    private Path resolver(String clave) {
        if (clave == null || clave.isBlank()) {
            throw new IllegalArgumentException("La clave de almacenamiento es obligatoria");
        }
        Path resuelto = raiz.resolve(clave).normalize();
        if (!resuelto.startsWith(raiz)) {
            throw new IllegalArgumentException("Clave de almacenamiento fuera del directorio raiz");
        }
        return resuelto;
    }
}
