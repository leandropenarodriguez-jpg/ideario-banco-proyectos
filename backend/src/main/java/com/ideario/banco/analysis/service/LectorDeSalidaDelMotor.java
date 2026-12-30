package com.ideario.banco.analysis.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ideario.banco.analysis.domain.DimensionDeRubrica;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis.Confianza;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis.Estado;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis.Hallazgo;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis.OrigenDelHallazgo;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis.ValoracionDeDimension;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Component;

/**
 * Convierte la respuesta cruda del modelo en el resultado tipado.
 *
 * <p>Es deliberadamente <strong>estricto</strong>: cualquier cosa que no encaje
 * —JSON mal formado, una dimensión desconocida, un estado que no existe, un
 * hallazgo sin origen— provoca un fallo y con él un reintento. No se rellena
 * nada por defecto ni se ignora lo que no se entiende: una salida a medias que
 * se acepta como buena es peor que un análisis fallido, porque nadie se entera.
 */
@Component
public class LectorDeSalidaDelMotor {

    private final ObjectMapper objectMapper;

    public LectorDeSalidaDelMotor(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public List<ValoracionDeDimension> leer(String contenido) {
        JsonNode raiz = comoJson(contenido);
        JsonNode dimensiones = raiz.get("dimensiones");

        if (dimensiones == null || !dimensiones.isArray()) {
            throw new SalidaDelMotorInvalidaException(
                    "La respuesta no trae el arreglo de dimensiones");
        }

        List<ValoracionDeDimension> valoraciones = new ArrayList<>();
        for (JsonNode nodo : dimensiones) {
            valoraciones.add(leerDimension(nodo));
        }
        return valoraciones;
    }

    private JsonNode comoJson(String contenido) {
        if (contenido == null || contenido.isBlank()) {
            throw new SalidaDelMotorInvalidaException("La respuesta del modelo llegó vacía");
        }
        try {
            return objectMapper.readTree(contenido);
        } catch (JsonProcessingException malFormado) {
            // No se transcribe la respuesta: puede llevar fragmentos del
            // documento, que es dato del usuario.
            throw new SalidaDelMotorInvalidaException(
                    "La respuesta del modelo no es JSON válido");
        }
    }

    private static ValoracionDeDimension leerDimension(JsonNode nodo) {
        DimensionDeRubrica dimension = dimensionDe(texto(nodo, "dimension"));
        Estado estado = estadoDe(texto(nodo, "estado"));

        List<Hallazgo> hallazgos = new ArrayList<>();
        JsonNode nodosDeHallazgos = nodo.get("hallazgos");
        if (nodosDeHallazgos != null && nodosDeHallazgos.isArray()) {
            for (JsonNode hallazgo : nodosDeHallazgos) {
                hallazgos.add(leerHallazgo(hallazgo));
            }
        }

        List<String> recomendaciones = new ArrayList<>();
        JsonNode nodosDeRecomendaciones = nodo.get("recomendaciones");
        if (nodosDeRecomendaciones != null && nodosDeRecomendaciones.isArray()) {
            nodosDeRecomendaciones.forEach(nodoTexto -> recomendaciones.add(nodoTexto.asText()));
        }

        return new ValoracionDeDimension(
                dimension, estado, texto(nodo, "valoracion"),
                List.copyOf(hallazgos), List.copyOf(recomendaciones),
                confianzaDe(texto(nodo, "confianza")));
    }

    private static Hallazgo leerHallazgo(JsonNode nodo) {
        String observacion = texto(nodo, "observacion");
        String tipo = texto(nodo, "origenTipo");
        String referencia = texto(nodo, "origenReferencia");

        if (observacion.isBlank()) {
            throw new SalidaDelMotorInvalidaException("Un hallazgo llegó sin observación");
        }
        // Sin origen no hay nada que verificar, y sin verificación no hay
        // diferencia entre una observación y una invención.
        if (tipo.isBlank() || referencia.isBlank()) {
            throw new SalidaDelMotorInvalidaException("Un hallazgo llegó sin citar su origen");
        }

        return new Hallazgo(observacion, new OrigenDelHallazgo(tipoDeOrigenDe(tipo), referencia));
    }

    private static String texto(JsonNode nodo, String campo) {
        JsonNode valor = nodo == null ? null : nodo.get(campo);
        return valor == null || valor.isNull() ? "" : valor.asText();
    }

    private static DimensionDeRubrica dimensionDe(String clave) {
        for (DimensionDeRubrica dimension : DimensionDeRubrica.values()) {
            if (dimension.clave().equalsIgnoreCase(clave)) {
                return dimension;
            }
        }
        throw new SalidaDelMotorInvalidaException("Dimensión desconocida en la respuesta");
    }

    private static Estado estadoDe(String valor) {
        return switch (valor.toLowerCase(Locale.ROOT)) {
            case "valorada" -> Estado.VALORADA;
            case "ausente" -> Estado.AUSENTE;
            default -> throw new SalidaDelMotorInvalidaException(
                    "Estado de dimensión desconocido en la respuesta");
        };
    }

    private static Confianza confianzaDe(String valor) {
        return switch (valor.toLowerCase(Locale.ROOT)) {
            case "alta" -> Confianza.ALTA;
            case "media" -> Confianza.MEDIA;
            case "baja" -> Confianza.BAJA;
            default -> throw new SalidaDelMotorInvalidaException(
                    "Nivel de confianza desconocido en la respuesta");
        };
    }

    private static OrigenDelHallazgo.Tipo tipoDeOrigenDe(String valor) {
        return switch (valor.toLowerCase(Locale.ROOT)) {
            case "campo_de_ficha" -> OrigenDelHallazgo.Tipo.CAMPO_DE_FICHA;
            case "bloque_de_texto" -> OrigenDelHallazgo.Tipo.BLOQUE_DE_TEXTO;
            default -> throw new SalidaDelMotorInvalidaException(
                    "Tipo de origen desconocido en la respuesta");
        };
    }

    /** El resultado final que se guarda, ya con su procedencia. */
    public static ResultadoDelAnalisis comoResultado(
            String versionDelPrompt, String modelo, List<ValoracionDeDimension> dimensiones) {
        return new ResultadoDelAnalisis(versionDelPrompt, modelo, dimensiones);
    }
}
