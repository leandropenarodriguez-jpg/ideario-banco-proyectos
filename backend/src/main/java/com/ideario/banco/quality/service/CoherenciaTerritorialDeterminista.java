package com.ideario.banco.quality.service;

import com.ideario.banco.quality.domain.Capacidad;
import com.ideario.banco.quality.domain.ElementoRevisado;
import com.ideario.banco.quality.domain.GravedadDelHallazgo;
import com.ideario.banco.quality.domain.Hallazgo;
import com.ideario.banco.quality.domain.ProyectoParaRevision;
import com.ideario.banco.quality.domain.TipoDeElementoRevisado;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/** Comprueba contradicciones territoriales observables sin aproximar límites municipales. */
@Component
public final class CoherenciaTerritorialDeterminista implements CapacidadDeterminista {

    private static final GravedadDelHallazgo GRAVEDAD =
            GravedadDelHallazgo.CONVIENE_CORREGIR;

    @Override
    public Capacidad capacidad() {
        return Capacidad.COHERENCIA_TERRITORIAL;
    }

    @Override
    public List<Hallazgo> revisar(ProyectoParaRevision proyecto) {
        if (proyecto.ubicaciones().isEmpty()) {
            return revisarUbicacionPrincipalImplicita(proyecto.municipioPrincipalId());
        }

        List<Hallazgo> hallazgos = new ArrayList<>();
        for (ProyectoParaRevision.Ubicacion ubicacion : proyecto.ubicaciones()) {
            revisarUbicacionExplicita(ubicacion, hallazgos);
        }
        agregarPrincipalAusente(proyecto, hallazgos);
        return List.copyOf(hallazgos);
    }

    private static List<Hallazgo> revisarUbicacionPrincipalImplicita(Long municipioPrincipalId) {
        if (municipioPrincipalId == null) {
            return List.of();
        }
        return List.of(Hallazgo.de(
                elementoDeMunicipio(municipioPrincipalId, "Municipio principal"),
                GRAVEDAD,
                "Ubica el municipio principal con una latitud y una longitud exactas."));
    }

    private static void revisarUbicacionExplicita(
            ProyectoParaRevision.Ubicacion ubicacion, List<Hallazgo> hallazgos) {

        if (ubicacion.municipioId() == null) {
            if (ubicacion.tienePunto()) {
                hallazgos.add(Hallazgo.de(
                        elementoDeUbicacion(ubicacion),
                        GRAVEDAD,
                        "Selecciona el municipio al que pertenece este punto."));
            }
            return;
        }

        if (!ubicacion.tienePunto()) {
            hallazgos.add(Hallazgo.de(
                    elementoDeUbicacion(ubicacion),
                    GRAVEDAD,
                    "Ubica este municipio con una latitud y una longitud exactas."));
            return;
        }

        // Nulo significa que todavía no existe una geometría oficial contra la cual comprobar.
        if (Boolean.FALSE.equals(ubicacion.puntoDentroDelMunicipio())) {
            hallazgos.add(Hallazgo.de(
                    elementoDeUbicacion(ubicacion),
                    GRAVEDAD,
                    "Corrige el punto porque está fuera del municipio seleccionado."));
        }
    }

    private static void agregarPrincipalAusente(
            ProyectoParaRevision proyecto, List<Hallazgo> hallazgos) {

        Long municipioPrincipalId = proyecto.municipioPrincipalId();
        if (municipioPrincipalId == null) {
            return;
        }
        boolean presente = proyecto.ubicaciones().stream()
                .anyMatch(ubicacion -> municipioPrincipalId.equals(ubicacion.municipioId()));
        if (!presente) {
            hallazgos.add(Hallazgo.de(
                    elementoDeMunicipio(municipioPrincipalId, "Municipio principal"),
                    GRAVEDAD,
                    "Incluye el municipio principal entre las ubicaciones del proyecto."));
        }
    }

    private static ElementoRevisado elementoDeUbicacion(
            ProyectoParaRevision.Ubicacion ubicacion) {
        String identificador = ubicacion.municipioId() == null
                ? Integer.toString(ubicacion.indice())
                : ubicacion.municipioId().toString();
        String nombre = ubicacion.municipioId() == null
                ? "Ubicación sin municipio"
                : "Municipio " + ubicacion.municipioId();
        return new ElementoRevisado(
                TipoDeElementoRevisado.UBICACION, identificador, nombre);
    }

    private static ElementoRevisado elementoDeMunicipio(Long municipioId, String nombre) {
        return new ElementoRevisado(
                TipoDeElementoRevisado.UBICACION, municipioId.toString(), nombre);
    }
}
