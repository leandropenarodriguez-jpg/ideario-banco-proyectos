package com.ideario.banco.shared.storage;

import com.ideario.banco.shared.config.StorageProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

@Configuration
@ConditionalOnProperty(name = "app.storage.mode", havingValue = "s3", matchIfMissing = true)
public class S3ClientConfig {

    /**
     * Activa el cliente S3 solo cuando el modo de almacenamiento es {@code s3}.
     * En desarrollo local el sistema opera por defecto sobre disco sin exigir
     * un contenedor MinIO/Silo.
     */
    @Bean
    S3Client s3Client(StorageProperties propiedades) {
        if (propiedades.endpoint() == null
                || propiedades.region() == null || propiedades.region().isBlank()
                || propiedades.bucket() == null || propiedades.bucket().isBlank()
                || propiedades.accessKey() == null || propiedades.accessKey().isBlank()
                || propiedades.secretKey() == null || propiedades.secretKey().isBlank()) {
            throw new IllegalStateException(
                    "El almacenamiento en modo s3 exige endpoint, region, bucket, accessKey y secretKey");
        }
        return S3Client.builder()
                .endpointOverride(propiedades.endpoint())
                .region(Region.of(propiedades.region()))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(propiedades.accessKey(), propiedades.secretKey())))
                .forcePathStyle(propiedades.pathStyleAccess())
                .build();
    }
}
