package com.ideario.banco.analysis.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ideario.banco.shared.config.AnalisisProperties;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * El adaptador contra un servidor HTTP de verdad, levantado aquí mismo.
 *
 * <p>No se llama a ningún proveedor externo —criterio de verificación del
 * bloque— pero tampoco se simula el cliente: lo que se comprueba es el recorrido
 * HTTP completo, incluidos los códigos de estado, las cabeceras y el corte por
 * tiempo. Un doble del cliente HTTP daría por buena la clasificación de errores
 * sin haberla ejercitado nunca.
 */
class AdaptadorHttpDelMotorTest {

    private static final String ESQUEMA = """
            {"type":"object","properties":{"dimensiones":{"type":"array"}}}""";

    private static final String RESPUESTA_CORRECTA = """
            {"id":"resp-1",
             "model":"modelo-real-v3",
             "choices":[{"index":0,
                         "message":{"role":"assistant","content":"{\\"dimensiones\\":[]}"},
                         "finish_reason":"stop"}],
             "usage":{"prompt_tokens":1200,"completion_tokens":340}}""";

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final AtomicReference<String> cuerpoRecibido = new AtomicReference<>();
    private final AtomicReference<String> autorizacionRecibida = new AtomicReference<>();

    private HttpServer servidor;
    private String endpoint;

    @BeforeEach
    void levantarElServidor() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        endpoint = "http://127.0.0.1:" + servidor.getAddress().getPort() + "/v1/chat/completions";
    }

    @AfterEach
    void bajarElServidor() {
        servidor.stop(0);
    }

    @Test
    void mandaLaInstruccionYElInsumoYDevuelveLoQueContesteElModelo() {
        responder(200, RESPUESTA_CORRECTA);

        RespuestaDelMotor respuesta =
                adaptador().analizar("Analiza esto", "Texto del proyecto", ESQUEMA);

        assertThat(respuesta.contenido()).isEqualTo("{\"dimensiones\":[]}");
        assertThat(respuesta.modelo()).isEqualTo("modelo-real-v3");
        assertThat(respuesta.unidadesEntrada()).isEqualTo(1200);
        assertThat(respuesta.unidadesSalida()).isEqualTo(340);
        assertThat(respuesta.duracionMs()).isNotNegative();
    }

    @Test
    void laPeticionLlevaLaClaveElModeloYElEsquemaExigido() throws Exception {
        responder(200, RESPUESTA_CORRECTA);

        adaptador().analizar("Analiza esto", "Texto del proyecto", ESQUEMA);

        assertThat(autorizacionRecibida.get()).isEqualTo("Bearer clave-de-prueba");

        JsonNode peticion = objectMapper.readTree(cuerpoRecibido.get());
        assertThat(peticion.path("model").asText()).isEqualTo("modelo-x");
        assertThat(peticion.path("messages").get(0).path("content").asText())
                .isEqualTo("Analiza esto");
        assertThat(peticion.path("messages").get(1).path("content").asText())
                .isEqualTo("Texto del proyecto");
        // Sin temperatura cero, dos análisis del mismo proyecto pueden decir
        // cosas distintas y nadie puede explicar por qué.
        assertThat(peticion.path("temperature").asDouble()).isZero();
        assertThat(peticion.path("response_format").path("type").asText())
                .isEqualTo("json_schema");
        assertThat(peticion.path("response_format").path("json_schema").path("strict").asBoolean())
                .isTrue();
        assertThat(peticion.path("response_format").path("json_schema").path("schema")
                .path("properties").has("dimensiones")).isTrue();
    }

    @Test
    void unProveedorSaturadoEsUnFalloPasajeroYSeRespetaLoQuePideEsperar() {
        responder(429, "{\"error\":\"rate limit\"}", "Retry-After", "7");

        assertThatThrownBy(() -> adaptador().analizar("i", "t", ESQUEMA))
                .isInstanceOf(FalloTransitorioDelMotor.class)
                .asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.type(
                        FalloTransitorioDelMotor.class))
                .satisfies(fallo -> assertThat(fallo.esperaSugerida())
                        .contains(Duration.ofSeconds(7)));
    }

    @Test
    void unErrorDelProveedorEsUnFalloPasajero() {
        responder(503, "{\"error\":\"service unavailable\"}");

        assertThatThrownBy(() -> adaptador().analizar("i", "t", ESQUEMA))
                .isInstanceOf(FalloTransitorioDelMotor.class)
                .hasMessageContaining("503");
    }

    @Test
    void unaClaveRechazadaNoSeReintenta() {
        // Reintentar una clave equivocada no la arregla: falla igual las veces
        // que se repita, así que tiene que salir del tipo que no se reintenta.
        responder(401, "{\"error\":\"invalid api key\"}");

        assertThatThrownBy(() -> adaptador().analizar("i", "t", ESQUEMA))
                .isInstanceOf(MotorNoDisponibleException.class)
                .isNotInstanceOf(FalloTransitorioDelMotor.class)
                .hasMessageContaining("401");
    }

    @Test
    void unaPeticionRechazadaNoSeReintenta() {
        responder(400, "{\"error\":\"bad request\"}");

        assertThatThrownBy(() -> adaptador().analizar("i", "t", ESQUEMA))
                .isInstanceOf(MotorNoDisponibleException.class)
                .isNotInstanceOf(FalloTransitorioDelMotor.class);
    }

    @Test
    void laClaveNoAparaceEnNingunMensajeDeError() {
        responder(401, "{\"error\":\"invalid api key\"}");

        assertThatThrownBy(() -> adaptador().analizar("i", "t", ESQUEMA))
                .hasMessageNotContaining("clave-de-prueba");
    }

    @Test
    void unaRespuestaSinContenidoEsUnFalloPasajero() {
        // Un 200 vacío es un proveedor con un mal día, no un análisis: si se
        // dejara pasar, el lector recibiría cadena vacía y diría que el modelo
        // no cumple el esquema, que es un diagnóstico equivocado.
        responder(200, "{\"model\":\"modelo-real-v3\",\"choices\":[]}");

        assertThatThrownBy(() -> adaptador().analizar("i", "t", ESQUEMA))
                .isInstanceOf(FalloTransitorioDelMotor.class)
                .hasMessageContaining("sin contenido");
    }

    @Test
    void siElProveedorTardaDemasiadoSeCortaYNoSeEsperaIndefinidamente() {
        servidor.createContext("/v1/chat/completions", intercambio -> {
            try {
                Thread.sleep(2000);
            } catch (InterruptedException interrumpido) {
                Thread.currentThread().interrupt();
            }
            responderCon(intercambio, 200, RESPUESTA_CORRECTA);
        });
        servidor.start();

        assertThatThrownBy(() -> adaptador(Duration.ofMillis(300))
                .analizar("i", "t", ESQUEMA))
                .isInstanceOf(FalloTransitorioDelMotor.class)
                .hasMessageContaining("tiempo");
    }

    @Test
    void sinEndpointConfiguradoElAdaptadorNoSeConsideraDisponible() {
        AdaptadorHttpDelMotor adaptador = new AdaptadorHttpDelMotor(
                propiedades("", "clave-de-prueba", Duration.ofSeconds(5)), objectMapper);

        assertThat(adaptador.estaDisponible()).isFalse();
        assertThat(adaptador.motivoDeIndisponibilidad()).contains("app.analisis.endpoint");
    }

    @Test
    void configuradoDelTodoElAdaptadorEstaDisponible() {
        assertThat(adaptador().estaDisponible()).isTrue();
        assertThat(adaptador().motivoDeIndisponibilidad()).isEmpty();
    }

    private AdaptadorHttpDelMotor adaptador() {
        return adaptador(Duration.ofSeconds(10));
    }

    private AdaptadorHttpDelMotor adaptador(Duration tiempoMaximo) {
        return new AdaptadorHttpDelMotor(
                propiedades(endpoint, "clave-de-prueba", tiempoMaximo), objectMapper);
    }

    private static AnalisisProperties propiedades(
            String endpoint, String apiKey, Duration tiempoMaximo) {
        return new AnalisisProperties(
                endpoint, apiKey, "modelo-x", "rubrica-v1",
                tiempoMaximo, 120000, 2, 5, Duration.ofMinutes(5));
    }

    private void responder(int codigo, String cuerpo, String... cabeceras) {
        servidor.createContext("/v1/chat/completions", intercambio -> {
            cuerpoRecibido.set(new String(
                    intercambio.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            autorizacionRecibida.set(intercambio.getRequestHeaders().getFirst("Authorization"));

            for (int i = 0; i + 1 < cabeceras.length; i += 2) {
                intercambio.getResponseHeaders().add(cabeceras[i], cabeceras[i + 1]);
            }
            responderCon(intercambio, codigo, cuerpo);
        });
        servidor.start();
    }

    private static void responderCon(HttpExchange intercambio, int codigo, String cuerpo)
            throws IOException {
        byte[] bytes = cuerpo.getBytes(StandardCharsets.UTF_8);
        intercambio.getResponseHeaders().add("Content-Type", "application/json");
        intercambio.sendResponseHeaders(codigo, bytes.length);
        intercambio.getResponseBody().write(bytes);
        intercambio.close();
    }
}
