package com.ideario.banco.analysis.service;

import com.ideario.banco.analysis.domain.DimensionDeRubrica;
import java.util.stream.Collectors;

/**
 * Esquema estricto al que debe ceñirse la respuesta del modelo.
 *
 * <p>Se emite con {@code additionalProperties: false} y con todos los campos
 * requeridos. Eso fuerza la <em>forma</em>, que es lo que la decodificación
 * restringida sabe garantizar; los <em>valores</em> los comprueba después
 * {@link VerificadorDeCitas}, porque la literatura muestra que un modelo puede
 * emitir JSON perfectamente válido con contenido inventado.
 *
 * <p>{@code origen} es obligatorio en cada hallazgo. Que el esquema lo exija no
 * garantiza que la cita sea real —el modelo puede inventarse una referencia—,
 * pero sí obliga a que exista algo que verificar.
 */
final class EsquemaDeLaRubrica {

    private EsquemaDeLaRubrica() {
    }

    static String json() {
        String claves = java.util.Arrays.stream(DimensionDeRubrica.values())
                .map(dimension -> "\"" + dimension.clave() + "\"")
                .collect(Collectors.joining(", "));

        return """
                {
                  "type": "object",
                  "additionalProperties": false,
                  "required": ["dimensiones"],
                  "properties": {
                    "dimensiones": {
                      "type": "array",
                      "items": {
                        "type": "object",
                        "additionalProperties": false,
                        "required": ["dimension", "estado", "valoracion", "hallazgos",
                                     "recomendaciones", "confianza"],
                        "properties": {
                          "dimension": { "type": "string", "enum": [%s] },
                          "estado": { "type": "string", "enum": ["valorada", "ausente"] },
                          "valoracion": { "type": "string" },
                          "hallazgos": {
                            "type": "array",
                            "items": {
                              "type": "object",
                              "additionalProperties": false,
                              "required": ["observacion", "origenTipo", "origenReferencia"],
                              "properties": {
                                "observacion": { "type": "string" },
                                "origenTipo": {
                                  "type": "string",
                                  "enum": ["campo_de_ficha", "bloque_de_texto"]
                                },
                                "origenReferencia": { "type": "string" }
                              }
                            }
                          },
                          "recomendaciones": { "type": "array", "items": { "type": "string" } },
                          "confianza": { "type": "string", "enum": ["alta", "media", "baja"] }
                        }
                      }
                    }
                  }
                }
                """.formatted(claves);
    }
}
