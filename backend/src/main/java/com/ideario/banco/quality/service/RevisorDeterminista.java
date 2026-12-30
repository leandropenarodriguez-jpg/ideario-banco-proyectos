package com.ideario.banco.quality.service;

import com.ideario.banco.quality.domain.Capacidad;
import com.ideario.banco.quality.domain.Hallazgo;
import com.ideario.banco.quality.domain.ProyectoParaRevision;
import com.ideario.banco.quality.domain.ResultadoDeRevision;
import com.ideario.banco.quality.domain.ResultadoDeRevision.RevisionDeCapacidad;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Service;

/** Recorre extensiones deterministas; no conoce tarifas, créditos ni modelos. */
@Service
public class RevisorDeterminista {

    static final int MAXIMO_DE_HALLAZGOS = 100;

    private final List<CapacidadDeterminista> revisiones;

    public RevisorDeterminista(List<CapacidadDeterminista> revisiones) {
        Map<Capacidad, CapacidadDeterminista> porCapacidad = new EnumMap<>(Capacidad.class);
        for (CapacidadDeterminista revision : revisiones) {
            Capacidad capacidad = Objects.requireNonNull(
                    revision.capacidad(), "Una revisión no declaró su capacidad");
            if (porCapacidad.putIfAbsent(capacidad, revision) != null) {
                throw new IllegalStateException(
                        "Hay dos revisiones deterministas para " + capacidad.clave());
            }
        }
        this.revisiones = porCapacidad.values().stream()
                .sorted(Comparator.comparingInt(revision -> revision.capacidad().ordinal()))
                .toList();
    }

    /**
     * Descubre las extensiones registradas sin obligar al orquestador a mantener
     * otra lista. Al añadir una sexta implementación, la puerta la evaluará sin
     * modificar este recorrido.
     */
    public List<Capacidad> capacidadesRegistradas() {
        return revisiones.stream().map(CapacidadDeterminista::capacidad).toList();
    }

    public ResultadoDeRevision revisar(
            ProyectoParaRevision proyecto, Collection<Capacidad> permitidas) {
        Objects.requireNonNull(proyecto, "proyecto");
        EnumSet<Capacidad> abiertas = permitidas == null || permitidas.isEmpty()
                ? EnumSet.noneOf(Capacidad.class)
                : EnumSet.copyOf(permitidas);

        List<RevisionDeCapacidad> resultados = new ArrayList<>();
        int restantes = MAXIMO_DE_HALLAZGOS;
        int total = 0;

        for (CapacidadDeterminista revision : revisiones) {
            if (!abiertas.contains(revision.capacidad())) {
                continue;
            }
            List<Hallazgo> hallazgos = List.copyOf(Objects.requireNonNull(
                    revision.revisar(proyecto),
                    "La capacidad " + revision.capacidad().clave() + " devolvió null"));
            int cuantos = Math.min(restantes, hallazgos.size());
            resultados.add(new RevisionDeCapacidad(
                    revision.capacidad(),
                    hallazgos.size(),
                    hallazgos.subList(0, cuantos)));
            total += hallazgos.size();
            restantes -= cuantos;
        }

        return new ResultadoDeRevision(
                proyecto.id(), resultados, total, total > MAXIMO_DE_HALLAZGOS);
    }
}
