package com.ideario.banco.quality.service;

import com.ideario.banco.quality.domain.Capacidad;
import com.ideario.banco.quality.domain.ElementoRevisado;
import com.ideario.banco.quality.domain.Hallazgo;
import com.ideario.banco.quality.domain.ProyectoParaRevision;
import com.ideario.banco.quality.domain.TipoDeElementoRevisado;
import java.util.List;
import org.springframework.stereotype.Component;

/** Señala títulos públicos parecidos sin afirmar que los proyectos sean iguales. */
@Component
public final class PosibleDuplicadoDeterminista implements CapacidadDeterminista {

    private static final int MAXIMO_HALLAZGOS = 10;

    @Override
    public Capacidad capacidad() {
        return Capacidad.POSIBLE_DUPLICADO;
    }

    @Override
    public List<Hallazgo> revisar(ProyectoParaRevision proyecto) {
        return proyecto.proyectosPublicadosComparables().stream()
                .sorted((primero, segundo) -> {
                    int porPorcentaje = Integer.compare(
                            segundo.porcentajeParecido(), primero.porcentajeParecido());
                    return porPorcentaje != 0
                            ? porPorcentaje
                            : primero.codigo().compareTo(segundo.codigo());
                })
                .limit(MAXIMO_HALLAZGOS)
                .map(PosibleDuplicadoDeterminista::comoHallazgo)
                .toList();
    }

    private static Hallazgo comoHallazgo(ProyectoParaRevision.ProyectoPublicado publicado) {
        ElementoRevisado elemento = new ElementoRevisado(
                TipoDeElementoRevisado.PROYECTO_PUBLICADO,
                publicado.codigo(),
                publicado.titulo());
        return Hallazgo.parecido(
                elemento,
                "Compara esta ficha con el proyecto publicado indicado antes de enviarla; "
                        + "el parecido del título orienta la revisión, pero no determina "
                        + "que sean el mismo proyecto.",
                publicado.porcentajeParecido(),
                publicado.enlace());
    }
}
