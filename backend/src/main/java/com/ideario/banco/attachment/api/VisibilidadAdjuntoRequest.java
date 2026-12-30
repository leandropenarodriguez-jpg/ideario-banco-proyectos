package com.ideario.banco.attachment.api;

import jakarta.validation.constraints.NotNull;

/** Elección explícita: omitirla no debe convertir un archivo en público ni privado. */
public record VisibilidadAdjuntoRequest(
        @NotNull(message = "Indica si el adjunto será público") Boolean publico) {
}
