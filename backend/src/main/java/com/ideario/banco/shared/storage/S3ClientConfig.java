package com.ideario.banco.shared.storage;

import com.ideario.banco.shared.config.StorageProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

@Configuration
public class S3ClientConfig {

    /**
     * MinIO expone la misma API de S3; solo cambian endpoint y credenciales. El
     * acceso por ruta es obligatorio contra MinIO —no resuelve subdominios por
     * bucket— y por eso viene configurado por perfil.
     */
    @Bean
    S3Client s3Client(StorageProperties propiedades) {
        return S3Client.builder()
                .endpointOverride(propiedades.endpoint())
                .region(Region.of(propiedades.region()))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(propiedades.accessKey(), propiedades.secretKey())))
                .forcePathStyle(propiedades.pathStyleAccess())
                .build();
    }
}
