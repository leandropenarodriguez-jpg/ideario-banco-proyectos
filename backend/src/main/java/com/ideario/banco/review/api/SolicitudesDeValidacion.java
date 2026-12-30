package com.ideario.banco.review.api;

import com.ideario.banco.ods.api.SolicitudesDeOds;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Cuerpos de las peticiones de validación. */
public final class SolicitudesDeValidacion {

    private SolicitudesDeValidacion() {
    }

    /**
     * La obligatoriedad de la observación no se declara aquí con
     * {@code @NotBlank}: depende de la decisión y es regla de negocio, así que
     * la impone el servicio.
     */
    public record DecisionRequest(
            @NotBlank(message = "La decisión es obligatoria") String decision,
            @Size(max = 5000, message = "La observación no puede superar los 5000 caracteres")
            String observacion,
            @Valid SolicitudesDeOds.Revision revisionOds) {
    }

    /** Cuerpo opcional: solo hace falta cuando la aprobación no validó los ODS. */
    public record PublicacionRequest(@Valid SolicitudesDeOds.Revision revisionOds) {
    }

    /**
     * El motivo sí es obligatorio siempre: una reversión sin explicación deja al
     * autor y a la auditoría sin saber por qué se deshizo una decisión firme.
     */
    public record ReversionRequest(
            @NotBlank(message = "El motivo de la reversión es obligatorio")
            @Size(max = 5000, message = "El motivo no puede superar los 5000 caracteres")
            String motivo) {
    }

    public record ObservacionRequest(
            @NotBlank(message = "La observación no puede estar vacía")
            @Size(max = 5000, message = "La observación no puede superar los 5000 caracteres")
            String contenido) {
    }
}
