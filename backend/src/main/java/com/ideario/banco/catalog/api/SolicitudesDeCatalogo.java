package com.ideario.banco.catalog.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class SolicitudesDeCatalogo {

    private SolicitudesDeCatalogo() {
    }

    public record NuevaCategoria(
            @NotBlank(message = "El nombre es obligatorio")
            @Size(max = 100, message = "El nombre admite hasta 100 caracteres") String nombre,

            @NotBlank(message = "La clave es obligatoria")
            @Pattern(
                    regexp = "[a-z0-9][a-z0-9-]{0,31}",
                    message = "La clave admite minúsculas, dígitos y guiones (hasta 32)")
            String clave) {
    }

    public record NuevoTipo(
            @NotBlank(message = "El nombre es obligatorio")
            @Size(max = 100, message = "El nombre admite hasta 100 caracteres") String nombre) {
    }

    /** La clave no aparece: es la identidad y no se renombra. */
    public record CambioDeNombre(
            @NotBlank(message = "El nombre es obligatorio")
            @Size(max = 100, message = "El nombre admite hasta 100 caracteres") String nombre) {
    }

    public record CambioDeEstado(
            @NotNull(message = "Indique si queda activa") Boolean activa) {
    }
}
