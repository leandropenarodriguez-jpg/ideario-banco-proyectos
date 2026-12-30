package com.ideario.banco.project.service;

import com.ideario.banco.shared.error.ValidationError;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/** Escalares del proyecto que necesita una revisión, sin sacar la entidad JPA. */
public record DatosDeProyectoParaRevision(
        Long id,
        Long propietarioId,
        String codigo,
        String titulo,
        Long municipioPrincipalId,
        boolean cadenaDeclarada,
        List<ValidationError> camposFaltantes,
        List<Ubicacion> ubicaciones) {

    public DatosDeProyectoParaRevision {
        id = Objects.requireNonNull(id, "id");
        propietarioId = Objects.requireNonNull(propietarioId, "propietarioId");
        codigo = Objects.requireNonNull(codigo, "codigo");
        camposFaltantes = List.copyOf(camposFaltantes == null ? List.of() : camposFaltantes);
        ubicaciones = List.copyOf(ubicaciones == null ? List.of() : ubicaciones);
    }

    public record Ubicacion(
            int indice,
            Long municipioId,
            BigDecimal latitud,
            BigDecimal longitud) {

        public Ubicacion {
            if (indice < 0) {
                throw new IllegalArgumentException(
                        "El índice de la ubicación no puede ser negativo");
            }
        }
    }
}
