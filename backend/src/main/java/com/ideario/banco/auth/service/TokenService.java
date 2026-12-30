package com.ideario.banco.auth.service;

import com.ideario.banco.shared.config.JwtProperties;
import com.ideario.banco.shared.security.UsuarioAutenticado;
import com.ideario.banco.user.service.CuentaAutenticable;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

/** Emisión de tokens de acceso y de refresco. */
@Service
public class TokenService {

    private static final int BYTES_TOKEN_REFRESCO = 32;

    private final JwtEncoder jwtEncoder;
    private final JwtProperties propiedades;
    private final SecureRandom aleatorio = new SecureRandom();

    public TokenService(JwtEncoder jwtEncoder, JwtProperties propiedades) {
        this.jwtEncoder = jwtEncoder;
        this.propiedades = propiedades;
    }

    /**
     * Access token corto y autocontenido. Lleva {@code sub}, {@code iat},
     * {@code exp} y {@code jti} (AGENTS.md §4) más el rol y el nombre, para que
     * la autorización no exija una consulta por petición. No lleva el correo:
     * un token es un dato que viaja y se almacena en el cliente.
     */
    public String emitirAccessToken(CuentaAutenticable cuenta, Instant ahora) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(String.valueOf(cuenta.id()))
                .issuedAt(ahora)
                .expiresAt(ahora.plus(propiedades.accessTokenTtl()))
                .id(UUID.randomUUID().toString())
                .claim(UsuarioAutenticado.CLAIM_ROL, List.of(cuenta.rol().name()))
                .claim(UsuarioAutenticado.CLAIM_NOMBRE, cuenta.nombre())
                .build();

        return jwtEncoder
                .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    /** 256 bits de entropía criptográfica: no es adivinable ni enumerable. */
    public String generarTokenDeRefresco() {
        byte[] material = new byte[BYTES_TOKEN_REFRESCO];
        aleatorio.nextBytes(material);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(material);
    }

    public Instant caducidadDelRefresco(Instant ahora) {
        return ahora.plus(propiedades.refreshTokenTtl());
    }

    /**
     * SHA-256 sin sal ni derivación lenta a propósito: el token ya es aleatorio
     * de 256 bits, así que no hay diccionario que probar y la búsqueda por hash
     * debe ser una consulta indexada.
     */
    public static String hashDe(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException imposible) {
            throw new IllegalStateException("SHA-256 debe existir en toda JVM", imposible);
        }
    }
}
