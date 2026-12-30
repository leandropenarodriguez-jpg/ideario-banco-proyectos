package com.ideario.banco.analysis.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.ideario.banco.shared.config.AnalisisProperties;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Habla con el proveedor por HTTP.
 *
 * <p>Usa el protocolo de <em>chat completions</em> con salida guiada por
 * esquema, que es el que aceptan la mayoría de proveedores y pasarelas. Esa es
 * la razón de elegirlo: el puerto promete que cambiar de modelo sea configurar
 * un endpoint y una clave, y solo se cumple si el formato de la conversación es
 * el común. Un proveedor con protocolo propio necesitará su propio adaptador, y
 * para eso está el puerto.
 *
 * <p>No hay reintento ni cortafuegos aquí: esto sabe hablar un protocolo y
 * {@link MotorResiliente} sabe cuándo insistir. Lo que sí decide es <strong>qué
 * fallo es pasajero</strong>, porque eso depende del protocolo y de nada más.
 *
 * <p>Ni la clave ni el insumo ni la respuesta aparecen en ningún mensaje de
 * error ni en ninguna traza (AGENTS.md §4): un error del proveedor se identifica
 * por su código, que es lo que hace falta para diagnosticarlo.
 */
public class AdaptadorHttpDelMotor implements MotorDeAnalisis {

    private static final Logger LOGGER = LoggerFactory.getLogger(AdaptadorHttpDelMotor.class);

    /** Más allá de esto el problema ya no es de conexión. */
    private static final Duration TOPE_DE_CONEXION = Duration.ofSeconds(10);

    private final AnalisisProperties propiedades;
    private final ObjectMapper objectMapper;
    private final HttpClient cliente;

    public AdaptadorHttpDelMotor(AnalisisProperties propiedades, ObjectMapper objectMapper) {
        this.propiedades = propiedades;
        this.objectMapper = objectMapper;
        this.cliente = HttpClient.newBuilder()
                .connectTimeout(menor(propiedades.tiempoMaximo(), TOPE_DE_CONEXION))
                .build();
    }

    @Override
    public boolean estaDisponible() {
        return propiedades.tieneProveedor();
    }

    @Override
    public String motivoDeIndisponibilidad() {
        return MotorDeshabilitado.motivoDe(propiedades);
    }

    @Override
    public RespuestaDelMotor analizar(String instruccion, String insumo, String esquemaJson) {
        if (!estaDisponible()) {
            throw new MotorNoDisponibleException(motivoDeIndisponibilidad());
        }

        HttpRequest peticion = HttpRequest.newBuilder(URI.create(propiedades.endpoint()))
                .timeout(propiedades.tiempoMaximo())
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .header("Authorization", "Bearer " + propiedades.apiKey())
                .POST(HttpRequest.BodyPublishers.ofString(
                        cuerpoDe(instruccion, insumo, esquemaJson), StandardCharsets.UTF_8))
                .build();

        long comienzo = System.currentTimeMillis();
        HttpResponse<String> respuesta = enviar(peticion);
        long duracion = System.currentTimeMillis() - comienzo;

        exigirRespuestaCorrecta(respuesta);
        return leer(respuesta.body(), duracion);
    }

    private HttpResponse<String> enviar(HttpRequest peticion) {
        try {
            return cliente.send(peticion, HttpResponse.BodyHandlers.ofString(
                    StandardCharsets.UTF_8));

        } catch (HttpTimeoutException agotado) {
            throw new FalloTransitorioDelMotor(
                    "El proveedor de análisis agotó el tiempo máximo de "
                            + propiedades.tiempoMaximo().toSeconds() + " segundos");

        } catch (IOException corte) {
            // Sin el mensaje de la excepción: puede traer la URL con parámetros.
            LOGGER.warn("No se pudo contactar con el proveedor de análisis: {}",
                    corte.getClass().getSimpleName());
            throw new FalloTransitorioDelMotor(
                    "No se pudo contactar con el proveedor de análisis");

        } catch (InterruptedException interrumpido) {
            Thread.currentThread().interrupt();
            throw new MotorNoDisponibleException(
                    "El análisis se interrumpió mientras hablaba con el proveedor");
        }
    }

    /**
     * Saturación, corte y errores del proveedor son pasajeros; una clave
     * rechazada o una petición mal formada no lo son, y reintentarlas solo
     * alarga la espera y gasta cuota.
     */
    private void exigirRespuestaCorrecta(HttpResponse<String> respuesta) {
        int codigo = respuesta.statusCode();
        if (codigo >= 200 && codigo < 300) {
            return;
        }

        LOGGER.warn("El proveedor de análisis respondió {}", codigo);

        if (codigo == 408 || codigo == 425 || codigo == 429 || codigo >= 500) {
            throw new FalloTransitorioDelMotor(
                    "El proveedor de análisis respondió " + codigo,
                    esperaQuePide(respuesta).orElse(null));
        }
        throw new MotorNoDisponibleException(
                "El proveedor de análisis rechazó la petición con " + codigo
                        + ". Revise app.analisis.endpoint, la clave y el modelo configurado.");
    }

    /**
     * {@code Retry-After} en segundos. La variante con fecha del estándar no se
     * interpreta: en esta familia de API no se usa, y adivinar mal el formato
     * daría una espera peor que la propia.
     */
    private static Optional<Duration> esperaQuePide(HttpResponse<String> respuesta) {
        return respuesta.headers().firstValue("Retry-After")
                .map(String::trim)
                .filter(valor -> valor.chars().allMatch(Character::isDigit))
                .filter(valor -> !valor.isEmpty())
                .map(valor -> Duration.ofSeconds(Long.parseLong(valor)));
    }

    private RespuestaDelMotor leer(String cuerpo, long duracionMs) {
        JsonNode raiz;
        try {
            raiz = objectMapper.readTree(cuerpo);
        } catch (JsonProcessingException ilegible) {
            throw new FalloTransitorioDelMotor(
                    "El proveedor de análisis devolvió una respuesta ilegible");
        }

        JsonNode contenido = raiz.path("choices").path(0).path("message").path("content");
        if (!contenido.isTextual() || contenido.asText().isBlank()) {
            // Dejarlo pasar como cadena vacía haría que el lector dijera que el
            // modelo no cumple el esquema, que es un diagnóstico equivocado.
            throw new FalloTransitorioDelMotor(
                    "El proveedor de análisis respondió sin contenido");
        }

        JsonNode consumo = raiz.path("usage");
        return new RespuestaDelMotor(
                contenido.asText(),
                raiz.path("model").asText(propiedades.modelo()),
                consumo.path("prompt_tokens").asInt(0),
                consumo.path("completion_tokens").asInt(0),
                duracionMs);
    }

    /**
     * La temperatura va a cero: sin eso, dos análisis del mismo proyecto pueden
     * decir cosas distintas y nadie puede explicar por qué, que es exactamente
     * lo que un banco de proyectos no se puede permitir defender ante un autor.
     */
    private String cuerpoDe(String instruccion, String insumo, String esquemaJson) {
        try {
            ObjectNode cuerpo = objectMapper.createObjectNode();
            cuerpo.put("model", propiedades.modelo());
            cuerpo.put("temperature", 0);

            ArrayNode mensajes = cuerpo.putArray("messages");
            // La instrucción va como mensaje de sistema y el material como
            // mensaje del usuario: mezclarlos deja al modelo sin frontera entre
            // lo que se le pide y lo que tiene que juzgar.
            mensajes.addObject().put("role", "system").put("content", instruccion);
            mensajes.addObject().put("role", "user").put("content", insumo);

            ObjectNode formato = cuerpo.putObject("response_format");
            formato.put("type", "json_schema");
            ObjectNode esquema = formato.putObject("json_schema");
            esquema.put("name", "rubrica_de_analisis");
            // El esquema estricto es necesario y no suficiente: la verificación
            // de citas sigue corriendo después, porque ningún modelo evaluado
            // pasa del 80% de exactitud de valores aun emitiendo JSON válido.
            esquema.put("strict", true);
            esquema.set("schema", objectMapper.readTree(esquemaJson));

            return objectMapper.writeValueAsString(cuerpo);

        } catch (JsonProcessingException imposible) {
            // El esquema lo genera el propio sistema: si no es JSON válido, es un
            // fallo de programación y no algo que el proveedor pueda arreglar.
            throw new IllegalStateException("El esquema de la rúbrica no es JSON válido");
        }
    }

    private static Duration menor(Duration una, Duration otra) {
        return una.compareTo(otra) <= 0 ? una : otra;
    }
}
