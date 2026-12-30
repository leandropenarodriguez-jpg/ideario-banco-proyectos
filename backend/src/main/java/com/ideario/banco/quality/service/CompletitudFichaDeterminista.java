package com.ideario.banco.quality.service;

import com.ideario.banco.quality.domain.Capacidad;
import com.ideario.banco.quality.domain.ElementoRevisado;
import com.ideario.banco.quality.domain.GravedadDelHallazgo;
import com.ideario.banco.quality.domain.Hallazgo;
import com.ideario.banco.quality.domain.ProyectoParaRevision;
import com.ideario.banco.quality.domain.TipoDeElementoRevisado;
import com.ideario.banco.shared.error.ValidationError;
import java.util.List;
import org.springframework.stereotype.Component;

/** Expone la misma validación que protege el envío, sin mantener una segunda lista de requisitos. */
@Component
public final class CompletitudFichaDeterminista implements CapacidadDeterminista {

    @Override
    public Capacidad capacidad() {
        return Capacidad.COMPLETITUD_FICHA;
    }

    @Override
    public List<Hallazgo> revisar(ProyectoParaRevision proyecto) {
        return proyecto.camposFaltantes().stream()
                .map(CompletitudFichaDeterminista::comoHallazgo)
                .toList();
    }

    private static Hallazgo comoHallazgo(ValidationError faltante) {
        return Hallazgo.de(
                new ElementoRevisado(
                        TipoDeElementoRevisado.CAMPO,
                        faltante.field(),
                        faltante.field()),
                GravedadDelHallazgo.IMPIDE_ENVIAR,
                faltante.message());
    }
}
