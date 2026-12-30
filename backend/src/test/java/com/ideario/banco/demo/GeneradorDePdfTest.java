package com.ideario.banco.demo;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

class GeneradorDePdfTest {

    private final byte[] pdf = GeneradorDePdf.documento(
            "Monitoreo comunitario de la calidad del agua",
            List.of("Primer párrafo del documento de demostración con acentuación y ñ.",
                    "Segundo párrafo con paréntesis (como este) y una barra invertida \\ literal."));

    /** La validación por magic bytes de la siguiente tarea comprueba esta cabecera. */
    @Test
    void empiezaConLaCabeceraDePdf() {
        assertThat(new String(pdf, 0, 5, StandardCharsets.ISO_8859_1)).isEqualTo("%PDF-");
    }

    @Test
    void terminaConLaMarcaDeFinDeArchivo() {
        String cola = new String(pdf, pdf.length - 6, 6, StandardCharsets.ISO_8859_1);
        assertThat(cola.strip()).isEqualTo("%%EOF");
    }

    @Test
    void declaraLaTablaDeReferenciasCruzadasYElCatalogo() {
        String contenido = new String(pdf, StandardCharsets.ISO_8859_1);

        assertThat(contenido).contains("xref", "trailer", "startxref", "/Type /Catalog", "/Type /Page");
        assertThat(contenido).contains("0000000000 65535 f");
    }

    /**
     * El desplazamiento declarado en {@code startxref} debe apuntar exactamente
     * a la palabra {@code xref}: si no, un lector estricto rechaza el archivo.
     */
    @Test
    void elDesplazamientoDeLaTablaApuntaDondeCorresponde() {
        String contenido = new String(pdf, StandardCharsets.ISO_8859_1);
        int marca = contenido.lastIndexOf("startxref");
        int desplazamiento = Integer.parseInt(
                contenido.substring(marca + "startxref".length()).strip().split("\\s+")[0]);

        assertThat(contenido.startsWith("xref", desplazamiento)).isTrue();
    }

    /** Un paréntesis sin escapar rompe el flujo de contenido y el PDF no abre. */
    @Test
    void escapaLosCaracteresReservadosDeLasCadenas() {
        String contenido = new String(pdf, StandardCharsets.ISO_8859_1);

        assertThat(contenido).contains("\\(como este\\)");
        assertThat(contenido).contains("\\\\ literal");
    }

    @Test
    void declaraUnaLongitudDeFlujoCoherente() {
        String contenido = new String(pdf, StandardCharsets.ISO_8859_1);
        int inicioDeclaracion = contenido.indexOf("/Length ");
        int longitudDeclarada = Integer.parseInt(
                contenido.substring(inicioDeclaracion + 8, contenido.indexOf(' ', inicioDeclaracion + 8)).strip());

        int inicioFlujo = contenido.indexOf("stream") + "stream\n".length();
        int finFlujo = contenido.indexOf("endstream");
        assertThat(finFlujo - inicioFlujo).isEqualTo(longitudDeclarada);
    }
}
