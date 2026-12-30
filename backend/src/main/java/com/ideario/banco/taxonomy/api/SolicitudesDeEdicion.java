package com.ideario.banco.taxonomy.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Cuerpos de las operaciones de edición manual.
 *
 * Ninguno admite `id`, `activa` ni el identificador del padre: la jerarquía
 * viaja en la ruta y el estado tiene su propia operación. Un campo que el
 * cliente no debe poder fijar simplemente no existe aquí.
 */
final class SolicitudesDeEdicion {

    private SolicitudesDeEdicion() {
    }

    record NuevaUniversidad(
            @NotBlank @Size(max = 150) String nombre,
            @NotBlank @Size(max = 32) String sigla,
            @NotBlank @Pattern(regexp = "\\d{5}", message = "El código DANE tiene cinco dígitos")
            String codigoMunicipioDane) {
    }

    /** Facultades y asignaturas comparten forma: nombre y código dentro del padre. */
    record NuevoNodoConCodigo(
            @NotBlank @Size(max = 150) String nombre,
            @NotBlank @Size(max = 32) String codigo) {
    }

    record NuevoGrupo(
            @NotBlank @Size(max = 150) String nombre,
            @NotBlank @Size(max = 32) String codigo,
            @NotBlank @Size(max = 16) String periodo) {
    }

    record CambioDeNombre(@NotBlank @Size(max = 150) String nombre) {
    }

    record CambioDeEstado(boolean activa) {
    }
}
