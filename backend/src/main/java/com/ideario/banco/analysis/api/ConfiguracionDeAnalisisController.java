package com.ideario.banco.analysis.api;

import com.ideario.banco.analysis.api.RespuestasDeAnalisis.ConfiguracionResponse;
import com.ideario.banco.analysis.domain.ModoDeAnalisis;
import com.ideario.banco.analysis.service.ConfiguracionDelAnalisisService;
import com.ideario.banco.analysis.service.MotorDeAnalisis;
import com.ideario.banco.shared.error.BusinessRuleViolationException;
import com.ideario.banco.shared.security.UsuarioAutenticado;
import com.ideario.banco.user.service.GestionDeCuentasService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Configuración del modo de análisis.
 *
 * <p>Leerla la puede cualquier administrador; cambiarla, solo el nivel superior
 * y reautenticándose. Encender el modo automático es entregar decisiones a una
 * máquina: no puede quedar a un clic de distancia de una sesión abierta y
 * desatendida, igual que la carga masiva de taxonomía.
 */
@Tag(name = "Análisis")
@RestController
@RequestMapping("/api/v1/configuracion/analisis")
public class ConfiguracionDeAnalisisController {

    private final ConfiguracionDelAnalisisService configuracion;
    private final MotorDeAnalisis motor;
    private final GestionDeCuentasService gestionDeCuentas;

    public ConfiguracionDeAnalisisController(
            ConfiguracionDelAnalisisService configuracion,
            MotorDeAnalisis motor,
            GestionDeCuentasService gestionDeCuentas) {
        this.configuracion = configuracion;
        this.motor = motor;
        this.gestionDeCuentas = gestionDeCuentas;
    }

    @Operation(summary = "Modo de análisis vigente y disponibilidad del motor. Administrador.")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @GetMapping
    public ConfiguracionResponse consultar() {
        return ConfiguracionResponse.de(
                configuracion.modoGlobal(),
                motor.estaDisponible(),
                motor.motivoDeIndisponibilidad());
    }

    /**
     * El {@code @PreAuthorize} solo puede exigir ADMINISTRADOR —es lo que el
     * token demuestra—, así que la marca de nivel superior la comprueba el
     * servicio contra la fila de la cuenta.
     */
    @Operation(summary = "Cambia el modo de análisis. Solo nivel superior, con reautenticación.")
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @PutMapping
    public ConfiguracionResponse cambiar(@Valid @RequestBody CambioDeModo solicitud) {
        Long actorId = UsuarioAutenticado.idActual();
        gestionDeCuentas.exigirNivelSuperiorReautenticado(actorId, solicitud.password());

        ModoDeAnalisis modo = modoDe(solicitud.modo());
        configuracion.cambiarModoGlobal(modo, actorId);

        return ConfiguracionResponse.de(
                modo, motor.estaDisponible(), motor.motivoDeIndisponibilidad());
    }

    private static ModoDeAnalisis modoDe(String valor) {
        try {
            return ModoDeAnalisis.desdeValorPersistido(valor);
        } catch (IllegalArgumentException desconocido) {
            throw new BusinessRuleViolationException(
                    "El modo debe ser automatico, semiautomatico o manual");
        }
    }

    /**
     * La contraseña se pide de nuevo aquí y no viaja en ningún otro sitio: es
     * reautenticación, no autenticación.
     */
    public record CambioDeModo(
            @NotBlank(message = "El modo es obligatorio") String modo,
            @NotBlank(message = "Hay que confirmar la contraseña") String password) {
    }
}
