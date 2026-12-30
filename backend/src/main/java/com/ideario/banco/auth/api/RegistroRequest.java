package com.ideario.banco.auth.api;

import com.ideario.banco.user.domain.RoleName;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Alta pública de un autor.
 *
 * <p>{@code rol} es un enum de dos valores, no {@link RoleName}: ADMINISTRADOR
 * no se rechaza, es que <em>no se puede expresar</em>. Un cuerpo que lo intente
 * no llega siquiera al servicio (RN-002).
 */
public record RegistroRequest(
        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 255, message = "El nombre admite hasta 255 caracteres") String nombre,

        @NotBlank(message = "El correo es obligatorio")
        @Email(message = "El correo no tiene un formato válido")
        @Size(max = 320, message = "El correo admite hasta 320 caracteres") String email,

        /*
         * Los requisitos se validan también aquí, no solo en el navegador: la
         * validación del cliente es comodidad, no control.
         */
        @NotBlank(message = "La contraseña es obligatoria")
        @Pattern(
                regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{12,72}$",
                message = "La contraseña exige al menos 12 caracteres, una mayúscula, "
                        + "una minúscula, un número y un símbolo")
        String password,

        @NotNull(message = "El rol es obligatorio") RolDeAutor rol,

        @NotBlank(message = "La institución es obligatoria")
        @Size(max = 255, message = "La institución admite hasta 255 caracteres") String institucion,

        @NotBlank(message = "El programa académico es obligatorio")
        @Size(max = 255, message = "El programa admite hasta 255 caracteres") String programa,

        @NotNull(message = "El municipio es obligatorio") Long municipioId,

        @AssertTrue(message = "Debe aceptar los términos y condiciones") boolean aceptaTerminos,

        @AssertTrue(message = "Debe autorizar el tratamiento de sus datos personales")
        boolean autorizaTratamiento,

        Long tutorId) {

    /** Roles que el registro público puede pedir. No hay más, por diseño. */
    public enum RolDeAutor {
        ESTUDIANTE,
        PROFESOR;

        public RoleName comoRoleName() {
            return this == PROFESOR ? RoleName.PROFESOR : RoleName.ESTUDIANTE;
        }
    }
}
