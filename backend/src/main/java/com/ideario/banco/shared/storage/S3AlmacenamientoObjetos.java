package com.ideario.banco.shared.storage;

import com.ideario.banco.shared.config.StorageProperties;
import java.io.InputStream;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

@Component
@ConditionalOnProperty(name = "app.storage.mode", havingValue = "s3", matchIfMissing = true)
public class S3AlmacenamientoObjetos implements AlmacenamientoObjetos {

    private final S3Client s3Client;
    private final StorageProperties propiedades;

    public S3AlmacenamientoObjetos(S3Client s3Client, StorageProperties propiedades) {
        this.s3Client = s3Client;
        this.propiedades = propiedades;
    }

    @Override
    public void guardar(String clave, byte[] contenido, String contentType) {
        s3Client.putObject(
                PutObjectRequest.builder()
                        .bucket(propiedades.bucket())
                        .key(clave)
                        .contentType(contentType)
                        .contentLength((long) contenido.length)
                        .build(),
                RequestBody.fromBytes(contenido));
    }

    @Override
    public boolean existe(String clave) {
        try {
            s3Client.headObject(HeadObjectRequest.builder()
                    .bucket(propiedades.bucket())
                    .key(clave)
                    .build());
            return true;
        } catch (NoSuchKeyException ausente) {
            return false;
        }
    }

    @Override
    public InputStream abrir(String clave) {
        return s3Client.getObject(GetObjectRequest.builder()
                .bucket(propiedades.bucket())
                .key(clave)
                .build());
    }

    @Override
    public void eliminar(String clave) {
        s3Client.deleteObject(DeleteObjectRequest.builder()
                .bucket(propiedades.bucket())
                .key(clave)
                .build());
    }
}
