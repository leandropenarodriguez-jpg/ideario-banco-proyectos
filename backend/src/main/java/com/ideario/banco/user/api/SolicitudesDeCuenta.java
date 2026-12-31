package com.ideario.banco.user.api;

import com.ideario.banco.user.domain.RoleName;
import com.ideario.banco.user.domain.SuspensionCuenta;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Cuerpos de las operaciones sobre cuentas.
 *
 * <p>Aquí <strong>no existe</strong> ningún campo para la marca de nivel
 * superior. No es que se ignore: no hay forma de expresarlo, y por eso ninguna
 * petición puede concederla (OWASP API3, BOPLA / asignación masiva). Tampoco
 * hay campo de actor: quién ejecuta sale del token.
 */
public final class SolicitudesDeCuenta {

    private SolicitudesDeCuenta() {
    }

    /** Roles asignables desde la aplicación. Los tres del sistema, sin más. */
    public enum RolAsignable {
        ADMINISTRADOR,
        ESTUDIANTE,
        PROFESOR;

        public RoleName comoRoleName() {
            return RoleName.valueOf(name());
        }
    }

    public record CambioDeRol(
            @NotNull(message = "El rol es obligatorio") RolAsignable rol) {
    }

    /** Grados admitidos en la petición; `NINGUNA` levanta la suspensión. */
    public enum GradoDeSuspension {
        NINGUNA,
        TOTAL,
        ENVIO;

        public SuspensionCuenta comoSuspension() {
            return SuspensionCuenta.valueOf(name());
        }
    }

    /** Resolución de una cuenta pendiente: aprobarla o rechazarla. */
    public record ResolucionDeCuenta(
            @NotNull(message = "Hay que indicar si la cuenta se aprueba o se rechaza")
            Boolean aprobar) {
    }

    public record CambioDeSuspension(
            @NotNull(message = "El grado de suspensión es obligatorio") GradoDeSuspension grado,

            @NotBlank(message = "El motivo es obligatorio")
            @Size(max = 500, message = "El motivo admite hasta 500 caracteres") String motivo) {
    }

    /** Alta directa de un docente oficial de la Universidad del Magdalena. */
    public record RegistroDeDocente(
            @NotBlank(message = "El nombre del docente es obligatorio")
            @Size(max = 255, message = "El nombre admite hasta 255 caracteres")
            String nombre,
            @NotBlank(message = "El correo institucional es obligatorio")
            @Email(message = "El correo institucional no tiene un formato válido")
            @Size(max = 255, message = "El correo admite hasta 255 caracteres")
            String correo,
            @NotBlank(message = "La contraseña inicial es obligatoria")
            @Size(min = 10, max = 128, message = "La contraseña inicial debe tener al menos 10 caracteres")
            String password,
            @Size(max = 255, message = "El programa o facultad admite hasta 255 caracteres")
            String programa) {
    }
}
