package com.ideario.banco.auth.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RefreshRequest(
        @NotBlank(message = "El token de refresco es obligatorio")
        @Size(max = 200, message = "El token de refresco no tiene un tamaño válido")
        String refreshToken) {

    @Override
    public String toString() {
        return "RefreshRequest{refreshToken=***}";
    }
}
