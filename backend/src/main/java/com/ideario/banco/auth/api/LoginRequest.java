package com.ideario.banco.auth.api;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * No incluye rol, estado ni identificador: el cliente no puede fijar nada que
 * determine sus propios permisos (RN-002).
 */
public record LoginRequest(
        @NotBlank(message = "El correo es obligatorio")
        @Email(message = "El correo no tiene un formato válido")
        @Size(max = 320, message = "El correo no puede superar 320 caracteres")
        String email,

        @NotBlank(message = "La contraseña es obligatoria")
        @Size(max = 200, message = "La contraseña no puede superar 200 caracteres")
        String password) {

    @Override
    public String toString() {
        return "LoginRequest{email=***}";
    }
}
