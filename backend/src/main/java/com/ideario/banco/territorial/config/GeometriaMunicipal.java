package com.ideario.banco.territorial.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Envelope;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.LinearRing;
import org.locationtech.jts.geom.Polygon;
import org.locationtech.jts.geom.prep.PreparedGeometry;
import org.locationtech.jts.geom.prep.PreparedGeometryFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * Los polígonos de los 197 municipios del Caribe, leídos una sola vez.
 *
 * <p>Fuente: <strong>DANE, Marco Geoestadístico Nacional 2025</strong>, capa 317
 * (Municipio), campo {@code MPIO_CDPMP}. Se une al catálogo por el código
 * DIVIPOLA de cinco caracteres, que es la clave que {@code municipalities}
 * ya tiene con restricción de unicidad desde la V1. Los 197 códigos del archivo
 * son exactamente los 197 que siembra la V16: ni falta ni sobra ninguno, y hay
 * una prueba que lo comprueba.
 *
 * <p>Igual que {@link GeometriaDelCaribe}, <strong>los polígonos no viven en la
 * base de datos</strong>: no cambian nunca y pesan. Por la misma razón no se
 * añadió PostGIS —sería una extensión en un esquema que deliberadamente no usa
 * ninguna—; el razonamiento completo está en el {@code pom.xml}, junto a la
 * dependencia.
 *
 * <p><strong>Cada municipio se prepara una vez.</strong> {@link PreparedGeometry}
 * construye por dentro un índice de segmentos, así que la primera consulta paga
 * la preparación y todas las demás son de microsegundos. Sin eso, cada
 * comprobación recorrería hasta mil seiscientos vértices.
 *
 * <p>Si el archivo falta o está mal formado, <strong>el arranque revienta</strong>:
 * es un error de empaquetado, y uno que se descubre en producción con la
 * comprobación territorial apagada en silencio es mucho más caro de
 * diagnosticar. Un desajuste de <em>datos</em> —un municipio del catálogo sin
 * polígono— no revienta nada: eso lo avisa
 * {@link com.ideario.banco.territorial.service.RevisionDeLaGeometriaTerritorial}.
 */
@Component
public class GeometriaMunicipal {

    private static final String RECURSO = "territorial/municipios-caribe.geojson";
    private static final String TIPO_MUNICIPIO = "municipio";

    /**
     * Factoría con el SRID de WGS 84. No se proyecta nada: las coordenadas se
     * usan tal cual vienen del archivo, en grados, y la contención es una
     * relación topológica que no depende de la proyección.
     */
    private static final GeometryFactory FABRICA = new GeometryFactory();

    private final Map<String, PreparedGeometry> porCodigoDane;
    private final Map<String, Envelope> cajaPorCodigoDane;

    public GeometriaMunicipal(ObjectMapper mapper) {
        JsonNode raiz = interpretar(mapper, leerBytes());

        Map<String, PreparedGeometry> preparados = new LinkedHashMap<>();
        Map<String, Envelope> cajas = new LinkedHashMap<>();

        for (JsonNode rasgo : raiz.path("features")) {
            JsonNode propiedades = rasgo.path("properties");
            String tipo = propiedades.path("tipo").asText();
            if (!TIPO_MUNICIPIO.equals(tipo)) {
                throw new IllegalStateException(
                        RECURSO + ": rasgo con `tipo` no reconocido: '" + tipo + "'");
            }
            String codigo = exigirCodigoDane(propiedades);

            // Un código repetido haría desaparecer un polígono en silencio. Con
            // ocho departamentos daba igual; con ciento noventa y siete
            // municipios un error de generación es mucho más probable, y un
            // municipio sin geometría deja de comprobarse sin que nadie lo note.
            if (preparados.containsKey(codigo)) {
                throw new IllegalStateException(
                        RECURSO + ": el código DANE " + codigo + " aparece más de una vez");
            }

            Geometry geometria = multiPoligonoDe(rasgo, codigo);
            preparados.put(codigo, PreparedGeometryFactory.prepare(geometria));
            cajas.put(codigo, geometria.getEnvelopeInternal());
        }

        if (preparados.isEmpty()) {
            throw new IllegalStateException(RECURSO + ": no trae ningún municipio");
        }
        this.porCodigoDane = Map.copyOf(new HashMap<>(preparados));
        this.cajaPorCodigoDane = Map.copyOf(new HashMap<>(cajas));
    }

    /**
     * Si el punto cae dentro del municipio, vacío si no hay geometría para ese
     * código.
     *
     * <p>Devolver {@code Optional} y no un booleano es lo que permite distinguir
     * «está fuera» de «no lo sé», y esa distinción es la que evita acusar a un
     * autor por un municipio que nosotros no cargamos.
     */
    public Optional<Boolean> contiene(String codigoDane, double latitud, double longitud) {
        PreparedGeometry municipio = porCodigoDane.get(codigoDane);
        if (municipio == null) {
            return Optional.empty();
        }
        // La caja descarta de un golpe casi todos los casos: un punto declarado
        // en otro departamento ni siquiera llega a tocar el índice de segmentos.
        Envelope caja = cajaPorCodigoDane.get(codigoDane);
        if (!caja.contains(longitud, latitud)) {
            return Optional.of(false);
        }
        return Optional.of(municipio.contains(
                FABRICA.createPoint(new Coordinate(longitud, latitud))));
    }

    /**
     * Distancia en grados del punto al borde del municipio. Vacío si no hay
     * geometría.
     *
     * <p>Se expone en grados y no en metros a propósito: quien decide la banda
     * de tolerancia es {@code quality}, que es donde vive la regla de negocio, y
     * convertir aquí obligaría a este cargador a saber a qué latitud está el
     * Caribe.
     */
    public Optional<Double> distanciaAlBorde(String codigoDane, double latitud, double longitud) {
        PreparedGeometry municipio = porCodigoDane.get(codigoDane);
        if (municipio == null) {
            return Optional.empty();
        }
        return Optional.of(municipio.getGeometry().getBoundary()
                .distance(FABRICA.createPoint(new Coordinate(longitud, latitud))));
    }

    /** Los códigos DANE con geometría, para el chequeo de arranque en los dos sentidos. */
    public Set<String> codigosConGeometria() {
        return porCodigoDane.keySet();
    }

    public int cuantosMunicipios() {
        return porCodigoDane.size();
    }

    /**
     * Construye el multipolígono del rasgo.
     *
     * <p>El archivo se genera con <strong>todo normalizado a MultiPolygon</strong>
     * y aquí se exige: el DANE devuelve la mayoría de municipios como
     * {@code Polygon} —192 de 197— y un consumidor que asuma un nivel de
     * anidamiento equivocado no falla, dibuja basura.
     */
    private static Geometry multiPoligonoDe(JsonNode rasgo, String codigo) {
        JsonNode geometria = rasgo.path("geometry");
        String tipo = geometria.path("type").asText();
        if (!"MultiPolygon".equals(tipo)) {
            throw new IllegalStateException(RECURSO + ": el municipio " + codigo
                    + " no es MultiPolygon sino '" + tipo + "'. El archivo se genera normalizado.");
        }
        JsonNode partes = geometria.path("coordinates");
        if (!partes.isArray() || partes.isEmpty()) {
            throw new IllegalStateException(
                    RECURSO + ": el municipio " + codigo + " no trae coordenadas");
        }

        List<Polygon> poligonos = new ArrayList<>();
        for (JsonNode parte : partes) {
            LinearRing exterior = anilloDe(parte.get(0), codigo);
            LinearRing[] agujeros = new LinearRing[Math.max(0, parte.size() - 1)];
            for (int i = 1; i < parte.size(); i++) {
                agujeros[i - 1] = anilloDe(parte.get(i), codigo);
            }
            poligonos.add(FABRICA.createPolygon(exterior, agujeros));
        }
        return FABRICA.createMultiPolygon(poligonos.toArray(new Polygon[0]));
    }

    /**
     * Un anillo del GeoJSON, en orden [longitud, latitud].
     *
     * <p>El anillo se cierra si el archivo no lo trajo cerrado: JTS lo exige y
     * el GeoJSON, en la práctica, no siempre lo cumple tras una simplificación.
     */
    private static LinearRing anilloDe(JsonNode anillo, String codigo) {
        if (anillo == null || !anillo.isArray() || anillo.size() < 4) {
            throw new IllegalStateException(
                    RECURSO + ": el municipio " + codigo + " trae un anillo con menos de cuatro puntos");
        }
        List<Coordinate> puntos = new ArrayList<>(anillo.size() + 1);
        for (JsonNode punto : anillo) {
            puntos.add(new Coordinate(punto.get(0).asDouble(), punto.get(1).asDouble()));
        }
        Coordinate primero = puntos.get(0);
        Coordinate ultimo = puntos.get(puntos.size() - 1);
        if (!primero.equals2D(ultimo)) {
            puntos.add(new Coordinate(primero));
        }
        return FABRICA.createLinearRing(puntos.toArray(new Coordinate[0]));
    }

    private static String exigirCodigoDane(JsonNode propiedades) {
        String codigo = propiedades.path("codigoDane").asText(null);
        if (codigo == null || codigo.isBlank()) {
            throw new IllegalStateException(RECURSO + ": hay un municipio sin código DANE,"
                    + " que es la única clave con la que se une a `municipalities`");
        }
        return codigo;
    }

    private static byte[] leerBytes() {
        try (InputStream entrada = new ClassPathResource(RECURSO).getInputStream()) {
            return entrada.readAllBytes();
        } catch (IOException error) {
            throw new IllegalStateException("No se pudo leer " + RECURSO
                    + ": la revisión territorial no puede comprobar dónde cae un punto", error);
        }
    }

    private static JsonNode interpretar(ObjectMapper mapper, byte[] contenido) {
        try {
            return mapper.readTree(contenido);
        } catch (IOException error) {
            throw new IllegalStateException(RECURSO + ": no es un GeoJSON legible", error);
        }
    }
}
