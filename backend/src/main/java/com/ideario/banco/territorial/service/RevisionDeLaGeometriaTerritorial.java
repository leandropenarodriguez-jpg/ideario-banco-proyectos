package com.ideario.banco.territorial.service;

import com.ideario.banco.territorial.config.GeometriaDelCaribe;
import com.ideario.banco.territorial.repository.MapaTerritorialRepository;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Comprueba al arrancar que el catálogo de departamentos y la geometría del
 * DANE hablan del mismo territorio.
 *
 * <p>El desajuste que persigue es silencioso: alguien añade un departamento a
 * {@code departments} y el mapa deja de pintarlo sin que nada falle. La API
 * responde 200, el JSON viene bien formado y solo falta un trozo del dibujo,
 * que es exactamente el tipo de fallo que se descubre delante del cliente.
 *
 * <p><strong>Avisa, no revienta.</strong> Que falte un contorno es un problema
 * de una capa de dibujo; tumbar el arranque por eso dejaría sin plataforma a
 * quien solo quería subir un proyecto. Lo que sí revienta es que el archivo
 * falte o esté corrupto, y de eso se encarga {@link GeometriaDelCaribe} al
 * construirse: aquello es un error de empaquetado y no debe llegar a arrancar.
 *
 * <p>Corre en {@code ApplicationReadyEvent} porque necesita la base de datos ya
 * migrada, cosa que en tiempo de construcción de los beans no está garantizada.
 */
@Component
public class RevisionDeLaGeometriaTerritorial {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(RevisionDeLaGeometriaTerritorial.class);

    private final MapaTerritorialRepository repositorio;
    private final GeometriaDelCaribe geometria;

    public RevisionDeLaGeometriaTerritorial(
            MapaTerritorialRepository repositorio, GeometriaDelCaribe geometria) {
        this.repositorio = repositorio;
        this.geometria = geometria;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void revisar() {
        var catalogo = repositorio.catalogoDeDepartamentos();

        List<String> sinGeometria = catalogo.stream()
                .filter(departamento ->
                        geometria.porCodigoDane(departamento.codigoDane()).isEmpty())
                .map(departamento -> departamento.nombre() + " (" + departamento.codigoDane() + ")")
                .toList();

        if (!sinGeometria.isEmpty()) {
            LOGGER.error(
                    "Estos departamentos están en el catálogo pero no tienen contorno en el"
                            + " archivo del DANE y no se dibujarán: {}. Hay que regenerar"
                            + " territorial/limites-caribe.geojson incluyéndolos.",
                    String.join(", ", sinGeometria));
            return;
        }

        LOGGER.info(
                "Geometría territorial lista: {} departamentos del catálogo con contorno",
                catalogo.size());
    }
}
