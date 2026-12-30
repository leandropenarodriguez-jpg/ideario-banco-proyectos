package com.ideario.banco.auth.service;

import com.ideario.banco.auth.domain.RefreshTokenEntity;
import com.ideario.banco.auth.repository.RefreshTokenRepository;
import com.ideario.banco.shared.security.UsuarioAutenticado;
import com.ideario.banco.user.service.CuentaAutenticable;
import com.ideario.banco.user.service.CuentaService;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final CuentaService cuentaService;
    private final RefreshTokenRepository refreshTokenRepository;
    private final TokenService tokenService;
    private final PasswordEncoder passwordEncoder;
    private final String hashSenuelo;

    public AuthService(
            CuentaService cuentaService,
            RefreshTokenRepository refreshTokenRepository,
            TokenService tokenService,
            PasswordEncoder passwordEncoder) {
        this.cuentaService = cuentaService;
        this.refreshTokenRepository = refreshTokenRepository;
        this.tokenService = tokenService;
        this.passwordEncoder = passwordEncoder;
        this.hashSenuelo = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    /**
     * RN-001. Los cuatro fallos posibles —correo inexistente, contraseña
     * incorrecta, cuenta desactivada y cuenta pendiente de aprobación— producen
     * la misma excepción.
     *
     * <p>El cotejo BCrypt se ejecuta siempre, incluso sin usuario, contra un
     * hash señuelo de la misma fuerza: sin eso el caso "correo inexistente"
     * respondería en microsegundos frente a los cientos de milisegundos de un
     * cotejo real, y esa diferencia de latencia enumera el directorio aunque el
     * cuerpo de la respuesta sea idéntico.
     */
    @Transactional
    public SesionEmitida iniciarSesion(String correo, String password) {
        Optional<CuentaAutenticable> posible = cuentaService.buscarPorCorreo(correo);
        String hashACotejar = posible.map(CuentaAutenticable::passwordHash).orElse(hashSenuelo);
        boolean contrasenaCorrecta = passwordEncoder.matches(password, hashACotejar);

        CuentaAutenticable cuenta = posible.orElseThrow(CredencialesInvalidasException::new);
        if (!contrasenaCorrecta || !cuenta.puedeAutenticarse()) {
            throw new CredencialesInvalidasException();
        }
        return emitirSesion(cuenta, Instant.now());
    }

    /**
     * Rotación: el token presentado se revoca y se entrega uno nuevo. Así una
     * copia robada deja de servir en cuanto el titular legítimo refresca, y el
     * reuso de un token ya rotado no autentica.
     */
    @Transactional
    public SesionEmitida refrescar(String tokenDeRefresco) {
        Instant ahora = Instant.now();
        RefreshTokenEntity vigente = refreshTokenRepository
                .findByTokenHash(TokenService.hashDe(tokenDeRefresco))
                .filter(token -> token.estaVigente(ahora))
                .orElseThrow(CredencialesInvalidasException::new);

        CuentaAutenticable cuenta = cuentaService.buscarPorId(vigente.getUserId())
                .filter(CuentaAutenticable::puedeAutenticarse)
                .orElseThrow(CredencialesInvalidasException::new);

        vigente.revocar(ahora);
        return emitirSesion(cuenta, ahora);
    }

    /**
     * Revoca sin confirmar si el token existía: responder distinto convertiría
     * el cierre de sesión en un oráculo de validez de tokens.
     */
    @Transactional
    public void cerrarSesion(String tokenDeRefresco) {
        refreshTokenRepository.findByTokenHash(TokenService.hashDe(tokenDeRefresco))
                .ifPresent(token -> token.revocar(Instant.now()));
    }

    @Transactional(readOnly = true)
    public CuentaAutenticable cuentaEnCurso() {
        Long id = UsuarioAutenticado.idActual();
        if (id == null) {
            throw new CredencialesInvalidasException();
        }
        return cuentaService.buscarPorId(id).orElseThrow(CredencialesInvalidasException::new);
    }

    private SesionEmitida emitirSesion(CuentaAutenticable cuenta, Instant ahora) {
        String tokenDeRefresco = tokenService.generarTokenDeRefresco();
        refreshTokenRepository.save(RefreshTokenEntity.emitir(
                cuenta.id(),
                TokenService.hashDe(tokenDeRefresco),
                tokenService.caducidadDelRefresco(ahora)));

        return new SesionEmitida(
                tokenService.emitirAccessToken(cuenta, ahora), tokenDeRefresco, cuenta);
    }
}
