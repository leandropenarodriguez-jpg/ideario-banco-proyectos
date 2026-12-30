package com.ideario.banco.analysis.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;

/** Extracción de texto de los adjuntos. */
class ExtractorDeTextoTest {

    private final ExtractorDeTexto extractor = new ExtractorDeTexto();

    @Test
    void extraeElTextoDeUnPdf() throws Exception {
        byte[] pdf = pdfCon("Planteamiento del problema del proyecto");

        TextoExtraido extraido = extractor.extraer("informe.pdf", pdf);

        assertThat(extraido.analizable()).isTrue();
        assertThat(extraido.texto()).contains("Planteamiento del problema");
    }

    @Test
    void extraeElTextoDeUnDocx() throws Exception {
        byte[] docx = docxCon("Metodología propuesta para el estudio");

        TextoExtraido extraido = extractor.extraer("anexo.docx", docx);

        assertThat(extraido.analizable()).isTrue();
        assertThat(extraido.texto()).contains("Metodología propuesta");
    }

    @Test
    void unPdfSinCapaDeTextoSeRegistraComoNoAnalizable() throws Exception {
        // Un escaneo: páginas sin texto seleccionable. No es un error del
        // sistema y el motivo tiene que permitir al autor adjuntar otra versión.
        byte[] pdf = pdfSinTexto();

        TextoExtraido extraido = extractor.extraer("escaneo.pdf", pdf);

        assertThat(extraido.analizable()).isFalse();
        assertThat(extraido.motivoDeDescarte()).contains("escaneo");
        assertThat(extraido.texto()).isEmpty();
    }

    @Test
    void unaImagenSeRegistraComoNoAnalizableSinIntentarReconocimiento() {
        TextoExtraido extraido = extractor.extraer("foto.jpg", new byte[] {1, 2, 3, 4});

        assertThat(extraido.analizable()).isFalse();
        assertThat(extraido.motivoDeDescarte()).contains("no se analiza en esta fase");
    }

    @Test
    void unPdfDanadoNoRevientaLaExtraccion() {
        // Contenido hostil o corrupto: el extractor devuelve un descarte con
        // motivo, nunca una excepción que tumbe el análisis entero.
        byte[] basura = "esto no es un PDF por mucho que se llame asi".getBytes();

        TextoExtraido extraido = extractor.extraer("falso.pdf", basura);

        assertThat(extraido.analizable()).isFalse();
        assertThat(extraido.motivoDeDescarte()).contains("no se pudo leer");
    }

    @Test
    void unDocumentoVacioSeRegistraComoNoAnalizable() {
        assertThat(extractor.extraer("vacio.pdf", new byte[0]).analizable()).isFalse();
    }

    @Test
    void unDocumentoQueSuperaElTopeNoSeAbre() {
        ExtractorDeTexto conTopeBajo = new ExtractorDeTexto(new LimitesDeExtraccion(
                100, 500, 50, 100, 1_000_000, java.time.Duration.ofSeconds(10)));

        TextoExtraido extraido = conTopeBajo.extraer("grande.pdf", new byte[200]);

        assertThat(extraido.analizable()).isFalse();
        assertThat(extraido.motivoDeDescarte()).contains("tamaño admitido");
    }

    @Test
    void unPdfConDemasiadasPaginasNoSeAbre() throws Exception {
        ExtractorDeTexto conPocasPaginas = new ExtractorDeTexto(new LimitesDeExtraccion(
                20_000_000, 2, 50, 100, 1_000_000, java.time.Duration.ofSeconds(10)));

        TextoExtraido extraido = conPocasPaginas.extraer("largo.pdf", pdfDe(5));

        assertThat(extraido.analizable()).isFalse();
        assertThat(extraido.motivoDeDescarte()).contains("páginas");
    }

    @Test
    void elTextoNuncaAparaceEnLaRepresentacionParaLogs() throws Exception {
        TextoExtraido extraido = extractor.extraer("informe.pdf", pdfCon("dato confidencial"));

        assertThat(extraido.toString()).doesNotContain("dato confidencial");
    }

    // ----- Utilidades --------------------------------------------------------

    private static byte[] pdfCon(String texto) throws Exception {
        try (PDDocument documento = new PDDocument()) {
            PDPage pagina = new PDPage();
            documento.addPage(pagina);
            try (PDPageContentStream contenido = new PDPageContentStream(documento, pagina)) {
                contenido.beginText();
                contenido.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                contenido.newLineAtOffset(50, 700);
                contenido.showText(texto);
                contenido.endText();
            }
            return comoBytes(documento);
        }
    }

    private static byte[] pdfSinTexto() throws Exception {
        try (PDDocument documento = new PDDocument()) {
            documento.addPage(new PDPage());
            return comoBytes(documento);
        }
    }

    private static byte[] pdfDe(int paginas) throws Exception {
        try (PDDocument documento = new PDDocument()) {
            for (int i = 0; i < paginas; i++) {
                documento.addPage(new PDPage());
            }
            return comoBytes(documento);
        }
    }

    private static byte[] comoBytes(PDDocument documento) throws Exception {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        documento.save(salida);
        return salida.toByteArray();
    }

    private static byte[] docxCon(String texto) throws Exception {
        try (XWPFDocument documento = new XWPFDocument()) {
            documento.createParagraph().createRun().setText(texto);
            ByteArrayOutputStream salida = new ByteArrayOutputStream();
            documento.write(salida);
            return salida.toByteArray();
        }
    }
}
