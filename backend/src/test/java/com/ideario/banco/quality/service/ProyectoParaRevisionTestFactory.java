package com.ideario.banco.quality.service;

import com.ideario.banco.quality.domain.ProyectoParaRevision;
import com.ideario.banco.shared.error.ValidationError;
import java.util.List;

final class ProyectoParaRevisionTestFactory {

    private ProyectoParaRevisionTestFactory() {
    }

    static ProyectoParaRevision proyecto(
            Long municipioPrincipalId,
            List<ValidationError> camposFaltantes,
            List<ProyectoParaRevision.Ubicacion> ubicaciones) {

        return new ProyectoParaRevision(
                1L,
                2L,
                "IDE-0001",
                "Proyecto de prueba",
                municipioPrincipalId,
                camposFaltantes,
                new ProyectoParaRevision.Cadena(
                        false, List.of(), List.of(), List.of(), List.of(), List.of()),
                ubicaciones,
                List.of());
    }
}
