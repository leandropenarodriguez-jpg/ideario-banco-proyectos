package com.ideario.banco.ods.api;

import com.ideario.banco.ods.domain.DeclaracionOds;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public final class SolicitudesDeOds {

    private SolicitudesDeOds() {
    }

    public record Reemplazo(
            /** Nulo solo cuando todavía no existe ninguna versión. */
            @Min(value = 1, message = "La versión esperada debe ser positiva")
            Integer versionEsperada,
            @NotNull(message = "La lista de contribuciones ODS es obligatoria")
            List<@Valid Contribucion> contribuciones) {

        public List<DeclaracionOds.Contribucion> comoDominio() {
            return contribuciones.stream().map(Contribucion::comoDominio).toList();
        }
    }

    public record Contribucion(
            @NotNull(message = "El número de ODS es obligatorio")
            @Min(value = 1, message = "El número de ODS debe estar entre 1 y 17")
            @Max(value = 17, message = "El número de ODS debe estar entre 1 y 17")
            Short numeroOds,
            boolean principal,
            @NotBlank(message = "La contribución al ODS no puede estar vacía")
            @Size(max = 2000, message = "La contribución al ODS admite hasta 2000 caracteres")
            String contribucion) {

        private DeclaracionOds.Contribucion comoDominio() {
            return new DeclaracionOds.Contribucion(numeroOds, principal, contribucion);
        }
    }

    public record Revision(
            @NotNull(message = "La declaración ODS es obligatoria") Long declaracionId,
            @NotEmpty(message = "Los resultados ODS son obligatorios")
            List<@Valid Resultado> resultados) {
    }

    public record Resultado(
            @NotNull(message = "La contribución ODS es obligatoria") Long contribucionId,
            @NotBlank(message = "El resultado ODS es obligatorio") String resultado,
            @Size(max = 2000, message = "La observación ODS admite hasta 2000 caracteres")
            String observacion) {
    }
}
