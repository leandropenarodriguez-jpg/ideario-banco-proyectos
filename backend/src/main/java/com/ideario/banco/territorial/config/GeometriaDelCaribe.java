package com.ideario.banco.territorial.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * La geometría del territorio, leída una sola vez del empaquetado.
 *
 * <p>Fuente: <strong>DANE, Marco Geoestadístico Nacional 2025</strong>, capa
 * Departamento. Se eligió el DANE y no otra fuente porque {@code
 * departments.dane_code} ya existe con restricción de unicidad: cualquier otro
 * origen obligaría a casar por nombre, y los nombres bailan —«Archipiélago de
 * San Andrés, Providencia y Santa Catalina» aparece escrito de media docena de
 * formas según quién publique el dato—. El código DANE no baila.
 *
 * <p>Los polígonos <strong>no viven en la base de datos</strong>. No cambian
 * nunca y pesan; los recuentos cambian con cada decisión y no pesan. Meterlos
 * en la respuesta de {@code /departamentos} reenviaría trescientos kilobytes
 * idénticos cada vez que alguien toca un filtro.
 *
 * <p>El contorno del país se obtuvo disolviendo los treinta y tres
 * departamentos <em>ya simplificados</em>, no simplificando el país por su
 * cuenta. Es la diferencia entre que la costa del velo gris y la de los ocho
 * departamentos sean la misma línea o que quede una franja gris sobre tierra.
 *
 * <p>Si el archivo falta o está mal formado, <strong>el arranque
 * revienta</strong>: eso es un error de empaquetado, y un error de empaquetado
 * que se descubre en producción con el mapa en blanco es mucho más caro de
 * diagnosticar que uno que no deja arrancar.
 */
@Component
public class GeometriaDelCaribe {

    private static final String RECURSO = "territorial/limites-caribe.geojson";
    private static final String TIPO_PAIS = "pais";
    private static final String TIPO_DEPARTAMENTO = "departamento";

    private final JsonNode pais;
    private final Map<String, JsonNode> porCodigoDane;
    private final String huella;

    public GeometriaDelCaribe(ObjectMapper mapper) {
        byte[] contenido = leerBytes();
        this.huella = huellaDe(contenido);
        JsonNode raiz = interpretar(mapper, contenido);

        JsonNode contorno = null;
        Map<String, JsonNode> departamentos = new LinkedHashMap<>();

        for (JsonNode rasgo : raiz.path("features")) {
            JsonNode propiedades = rasgo.path("properties");
            JsonNode geometria = exigirGeometria(rasgo);

            switch (propiedades.path("tipo").asText()) {
                case TIPO_PAIS -> contorno = geometria;
                case TIPO_DEPARTAMENTO -> departamentos.put(
                        exigirCodigoDane(propiedades), geometria);
                default -> throw new IllegalStateException(
                        RECURSO + ": rasgo sin un `tipo` reconocible");
            }
        }

        if (contorno == null) {
            throw new IllegalStateException(
                    RECURSO + ": falta el contorno del país, que es el recorte del velo");
        }
        if (departamentos.isEmpty()) {
            throw new IllegalStateException(RECURSO + ": no trae ningún departamento");
        }

        this.pais = contorno;
        this.porCodigoDane = Map.copyOf(new HashMap<>(departamentos));
    }

    /** Los polígonos del país, ya en el orden [longitud, latitud] del GeoJSON. */
    public JsonNode pais() {
        return pais;
    }

    /**
     * La geometría de un departamento, si el archivo la trae.
     *
     * <p>Devuelve vacío en vez de reventar porque quien pregunta es una
     * petición del mapa, no el arranque: un departamento del catálogo sin
     * territorio es un desajuste de datos que hay que gritar en el registro,
     * no una razón para tumbar la API entera.
     */
    public Optional<JsonNode> porCodigoDane(String codigoDane) {
        return Optional.ofNullable(porCodigoDane.get(codigoDane));
    }

    /** Los códigos DANE con geometría, para el chequeo de arranque. */
    public Set<String> codigosConGeometria() {
        return porCodigoDane.keySet();
    }

    /**
     * Huella del archivo, para que la respuesta pueda llevar un ETag.
     *
     * <p>Se calcula sobre los bytes del recurso una sola vez, en el arranque:
     * el archivo no cambia mientras la aplicación viva.
     */
    public String huella() {
        return huella;
    }

    private byte[] leerBytes() {
        try (InputStream entrada = new ClassPathResource(RECURSO).getInputStream()) {
            return entrada.readAllBytes();
        } catch (IOException error) {
            throw new IllegalStateException(
                    "No se pudo leer " + RECURSO + ": el mapa no puede dibujar el territorio",
                    error);
        }
    }

    private JsonNode interpretar(ObjectMapper mapper, byte[] contenido) {
        try {
            return mapper.readTree(contenido);
        } catch (IOException error) {
            throw new IllegalStateException(RECURSO + ": no es un GeoJSON legible", error);
        }
    }

    private static String huellaDe(byte[] contenido) {
        try {
            byte[] resumen = MessageDigest.getInstance("SHA-256").digest(contenido);
            return HexFormat.of().formatHex(resumen, 0, 16);
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException("SHA-256 no disponible", error);
        }
    }

    private JsonNode exigirGeometria(JsonNode rasgo) {
        JsonNode geometria = rasgo.path("geometry").path("coordinates");
        if (!geometria.isArray() || geometria.isEmpty()) {
            throw new IllegalStateException(RECURSO + ": hay un rasgo sin coordenadas");
        }
        return geometria;
    }

    private String exigirCodigoDane(JsonNode propiedades) {
        String codigo = propiedades.path("codigoDane").asText(null);
        if (codigo == null || codigo.isBlank()) {
            throw new IllegalStateException(
                    RECURSO + ": hay un departamento sin código DANE, que es la única"
                            + " clave con la que se une a la tabla `departments`");
        }
        return codigo;
    }
}
