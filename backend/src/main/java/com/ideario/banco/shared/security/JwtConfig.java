package com.ideario.banco.shared.security;

import com.ideario.banco.shared.config.JwtProperties;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

@Configuration
public class JwtConfig {

    /**
     * La clave sale de {@code app.security.jwt.secret}, que {@link JwtProperties}
     * ya valida en el arranque con al menos 256 bits reales. Aquí no se admite
     * ningún valor por defecto: sin secreto la aplicación no levanta.
     */
    @Bean
    SecretKey claveDeFirma(JwtProperties propiedades) {
        return new SecretKeySpec(
                propiedades.secret().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey claveDeFirma) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(claveDeFirma));
    }

    /**
     * Fija el algoritmo esperado: un decodificador que acepte cualquiera
     * permite que un token firmado con otro algoritmo se dé por válido.
     */
    @Bean
    JwtDecoder jwtDecoder(SecretKey claveDeFirma) {
        return NimbusJwtDecoder.withSecretKey(claveDeFirma)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
    }
}
