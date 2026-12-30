package com.ideario.banco.taxonomy.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Aplicación de una carga: exige reautenticación. Un token robado no basta
 * para reescribir la taxonomía; la contraseña se coteja con BCrypt antes de
 * tocar nada y nunca se registra en logs.
 */
public record AplicacionDeCargaRequest(
        @NotBlank(message = "La contraseña es obligatoria") String password,
        @NotNull(message = "La carga es obligatoria") CargaDeTaxonomia carga) {

    /** Sin contraseña: esta representación puede acabar en logs y trazas. */
    @Override
    public String toString() {
        return "AplicacionDeCargaRequest{carga=" + (carga == null ? null : carga.version()) + "}";
    }
}
