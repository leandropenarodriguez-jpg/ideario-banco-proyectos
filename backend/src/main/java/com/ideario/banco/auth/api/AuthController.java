package com.ideario.banco.auth.api;

import com.ideario.banco.auth.service.AuthService;
import com.ideario.banco.user.service.RegistroDeAutoresService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Autenticación")
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final RegistroDeAutoresService registroDeAutoresService;

    public AuthController(
            AuthService authService, RegistroDeAutoresService registroDeAutoresService) {
        this.authService = authService;
        this.registroDeAutoresService = registroDeAutoresService;
    }

    /**
     * El alta no devuelve sesión: el usuario entra después por {@code /login}.
     * Así el registro no se convierte en una segunda puerta de autenticación.
     */
    @Operation(summary = "Registra un autor. Público. El profesor queda pendiente de aprobación.")
    @PostMapping("/registro")
    public ResponseEntity<RegistroResponse> registro(@Valid @RequestBody RegistroRequest solicitud) {
        RegistroResponse creado = RegistroResponse.de(registroDeAutoresService.registrar(
                solicitud.nombre(),
                solicitud.email(),
                solicitud.password(),
                solicitud.rol().comoRoleName(),
                solicitud.institucion(),
                solicitud.programa(),
                solicitud.municipioId(),
                solicitud.aceptaTerminos(),
                solicitud.autorizaTratamiento(),
                solicitud.tutorId()));
        return ResponseEntity.created(URI.create("/api/v1/auth/yo")).body(creado);
    }

    @Operation(summary = "Inicia sesión. Público. Exige cuenta activa y aprobada (RN-001).")
    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest solicitud) {
        return LoginResponse.de(authService.iniciarSesion(solicitud.email(), solicitud.password()));
    }

    @Operation(summary = "Rota el token de refresco y emite un nuevo acceso. Público con refresco válido.")
    @PostMapping("/refresh")
    public LoginResponse refresh(@Valid @RequestBody RefreshRequest solicitud) {
        return LoginResponse.de(authService.refrescar(solicitud.refreshToken()));
    }

    @Operation(summary = "Revoca el token de refresco. Cualquier rol autenticado.")
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@Valid @RequestBody RefreshRequest solicitud) {
        authService.cerrarSesion(solicitud.refreshToken());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Devuelve la identidad del token en curso. Cualquier rol autenticado.")
    @GetMapping("/yo")
    public UsuarioResponse yo() {
        return UsuarioResponse.de(authService.cuentaEnCurso());
    }
}
