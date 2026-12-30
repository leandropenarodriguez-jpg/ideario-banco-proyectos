package com.ideario.banco.demo;

import java.util.List;

/**
 * Rúbricas de demostración, para poder mirar la pantalla del análisis sin tener
 * un proveedor conectado.
 *
 * <p>El nombre del modelo dice lo que es y la pantalla lo enseña: nadie puede
 * confundir esto con la salida de un modelo real. Las citas apuntan a campos que
 * el proyecto sembrado tiene rellenos de verdad, así que comprobar un hallazgo
 * funciona igual que funcionará el día que haya clave.
 *
 * <p>Se siembran dos casos y no uno. El limpio enseña cómo se lee una rúbrica
 * completa; el otro trae una dimensión <em>ausente</em> y otra con confianza
 * <em>baja</em>, que es el caso que de verdad hay que saber leer —y el que en
 * modo automático provoca una devolución en vez de una aprobación—.
 */
final class TextosDeAnalisisDemo {

    static final String MODELO = "demostracion-sin-proveedor";
    static final String VERSION_DEL_PROMPT = "rubrica-v1";

    private TextosDeAnalisisDemo() {
    }

    static String rubrica(boolean limpio, List<String> camposCitables) {
        StringBuilder json = new StringBuilder("{\"versionDelPrompt\":\"")
                .append(VERSION_DEL_PROMPT)
                .append("\",\"modelo\":\"").append(MODELO).append("\",\"dimensiones\":[");

        Dimension[] dimensiones = limpio ? LIMPIA : CON_HUECOS;
        for (int i = 0; i < dimensiones.length; i++) {
            if (i > 0) {
                json.append(',');
            }
            json.append(dimensiones[i].comoJson(campo(camposCitables, i)));
        }
        return json.append("]}").toString();
    }

    /** Reparte las citas entre los campos que el proyecto sí tiene. */
    private static String campo(List<String> camposCitables, int indice) {
        return camposCitables.isEmpty()
                ? "titulo"
                : camposCitables.get(indice % camposCitables.size());
    }

    private record Dimension(
            String clave, String estado, String valoracion,
            String hallazgo, String recomendacion, String confianza) {

        /**
         * Se escribe con la forma de {@code ResultadoDelAnalisis} ya serializado
         * —claves de enum en mayúscula y {@code origen} anidado—, que es lo que
         * guarda {@code result_json}. La salida cruda del motor tiene otra forma
         * —{@code origenTipo} plano, minúsculas— y solo la entiende el lector;
         * confundirlas deja la pantalla sin poder leer la cita.
         */
        String comoJson(String campo) {
            if ("ausente".equals(estado)) {
                return """
                        {"dimension":"%s","estado":"AUSENTE","valoracion":"",
                         "hallazgos":[],"recomendaciones":["%s"],"confianza":"BAJA"}"""
                        .formatted(clave.toUpperCase(java.util.Locale.ROOT), recomendacion);
            }
            return """
                    {"dimension":"%s","estado":"VALORADA","valoracion":"%s",
                     "hallazgos":[{"observacion":"%s",
                                   "origen":{"tipo":"CAMPO_DE_FICHA","referencia":"%s"}}],
                     "recomendaciones":["%s"],"confianza":"%s"}"""
                    .formatted(clave.toUpperCase(java.util.Locale.ROOT), valoracion, hallazgo,
                            campo, recomendacion, confianza.toUpperCase(java.util.Locale.ROOT));
        }
    }

    private static final Dimension[] LIMPIA = {
        new Dimension("planteamiento", "valorada",
                "El problema está delimitado en territorio y población, y se sostiene con datos "
                        + "de la zona.",
                "Nombra el municipio y la población afectada sin quedarse en generalidades.",
                "Añadir la fuente de las cifras que se citan.", "alta"),
        new Dimension("coherencia", "valorada",
                "Los objetivos responden al problema planteado y la metodología alcanza a "
                        + "cubrirlos.",
                "Cada objetivo específico tiene su correspondencia en una fase de la metodología.",
                "Numerar las fases para que la correspondencia se vea de un vistazo.", "alta"),
        new Dimension("rigor", "valorada",
                "El diseño es adecuado al tipo de pregunta y declara sus límites.",
                "Declara el muestreo y reconoce lo que el estudio no podrá concluir.",
                "Detallar el tamaño de muestra previsto.", "media"),
        new Dimension("viabilidad", "valorada",
                "El alcance encaja en el tiempo de un proyecto de aula y no exige recursos "
                        + "fuera de lo ordinario.",
                "El cronograma cabe en un semestre académico.",
                "Prever qué pasa si el trabajo de campo se retrasa.", "media"),
        new Dimension("impacto", "valorada",
                "El beneficio esperado es concreto y se puede comprobar después.",
                "Señala quién se beneficia y en qué se notaría.",
                "Definir cómo se mediría ese beneficio al terminar.", "alta"),
        new Dimension("completitud", "valorada",
                "La ficha está completa y no deja secciones sin diligenciar.",
                "Todas las secciones obligatorias tienen contenido propio.",
                "Revisar la ortografía del resumen antes de publicar.", "alta"),
    };

    private static final Dimension[] CON_HUECOS = {
        new Dimension("planteamiento", "valorada",
                "El problema se enuncia, pero se apoya en afirmaciones generales sin respaldo.",
                "Describe la situación sin citar ninguna fuente ni dato local.",
                "Sostener el problema con al menos una cifra de la zona.", "media"),
        new Dimension("coherencia", "valorada",
                "Hay objetivos que la metodología no llega a cubrir.",
                "El objetivo específico sobre percepción comunitaria no aparece en la metodología.",
                "Añadir la fase que responda a ese objetivo, o retirarlo.", "media"),
        new Dimension("rigor", "valorada",
                "No se puede juzgar la solidez con lo que la ficha declara.",
                "La metodología no dice cómo se seleccionan los participantes.",
                "Explicar el criterio de selección y el tamaño de muestra.", "baja"),
        new Dimension("viabilidad", "valorada",
                "El alcance parece amplio para el tiempo disponible, aunque no se declara "
                        + "cronograma.",
                "El trabajo de campo abarca varios municipios sin plazo declarado.",
                "Acotar el territorio o declarar el cronograma.", "media"),
        new Dimension("impacto", "ausente",
                "", "",
                "Describir a quién beneficia el proyecto y en qué se notaría.", "baja"),
        new Dimension("completitud", "valorada",
                "Faltan secciones que la ficha exige.",
                "El impacto esperado está vacío.",
                "Diligenciar el impacto esperado antes de volver a enviar.", "media"),
    };
}
