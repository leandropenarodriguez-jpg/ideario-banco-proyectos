package com.ideario.banco.analysis.service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Locale;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Saca el texto de un adjunto.
 *
 * <p>Procesa contenido que sube un usuario, así que no confía en nada de lo que
 * el documento diga de sí mismo: ni en su extensión, ni en su número declarado
 * de páginas, ni en las referencias que traiga dentro.
 *
 * <p><strong>Nada externo se resuelve.</strong> Un PDF puede traer referencias a
 * recursos remotos y contenido activo; PDFBox no los sigue al extraer texto, y
 * este extractor no abre ninguna vía para que lo haga. Es lo que impide que
 * analizar un documento se convierta en una petición saliente desde el servidor.
 */
@Component
public class ExtractorDeTexto {

    private static final Logger LOGGER = LoggerFactory.getLogger(ExtractorDeTexto.class);

    private final LimitesDeExtraccion limites;

    public ExtractorDeTexto(LimitesDeExtraccion limites) {
        this.limites = limites;
    }

    public ExtractorDeTexto() {
        this(LimitesDeExtraccion.porDefecto());
    }

    /**
     * @param nombre  nombre original, solo para elegir estrategia y explicar el
     *                descarte; nunca se usa como ruta
     */
    public TextoExtraido extraer(String nombre, byte[] contenido) {
        if (contenido == null || contenido.length == 0) {
            return TextoExtraido.noAnalizable("El documento está vacío");
        }
        if (contenido.length > limites.maxBytesPorDocumento()) {
            return TextoExtraido.noAnalizable("El documento supera el tamaño admitido");
        }

        String enMinusculas = nombre == null ? "" : nombre.toLowerCase(Locale.ROOT);
        if (enMinusculas.endsWith(".pdf")) {
            return desdePdf(contenido);
        }
        if (enMinusculas.endsWith(".docx")) {
            return desdeDocx(contenido);
        }
        // Las imágenes se registran como no analizables: el reconocimiento
        // óptico queda explícitamente fuera de esta fase.
        return TextoExtraido.noAnalizable(
                "El formato del documento no se analiza en esta fase");
    }

    private TextoExtraido desdePdf(byte[] contenido) {
        try (PDDocument documento = Loader.loadPDF(contenido)) {
            if (documento.isEncrypted()) {
                return TextoExtraido.noAnalizable("El PDF está protegido y no se puede leer");
            }
            if (documento.getNumberOfPages() > limites.maxPaginas()) {
                return TextoExtraido.noAnalizable("El PDF supera el número de páginas admitido");
            }

            PDFTextStripper extractor = new PDFTextStripper();
            extractor.setSortByPosition(true);
            String texto = extractor.getText(documento);

            if (texto == null || texto.isBlank()) {
                // Un PDF escaneado no tiene capa de texto. No es un error del
                // sistema y decirlo así permite al autor adjuntar otra versión.
                return TextoExtraido.noAnalizable(
                        "El PDF no tiene texto seleccionable; puede ser un escaneo");
            }
            return TextoExtraido.de(texto);

        } catch (IOException | RuntimeException fallo) {
            // Se registra el tipo, nunca el contenido: es dato del usuario.
            LOGGER.warn("No se pudo extraer texto de un PDF: {}", fallo.getClass().getSimpleName());
            return TextoExtraido.noAnalizable("El PDF no se pudo leer; puede estar dañado");
        }
    }

    private TextoExtraido desdeDocx(byte[] contenido) {
        try (XWPFDocument documento = new XWPFDocument(new ByteArrayInputStream(contenido));
                XWPFWordExtractor extractor = new XWPFWordExtractor(documento)) {

            String texto = extractor.getText();
            if (texto == null || texto.isBlank()) {
                return TextoExtraido.noAnalizable("El documento no contiene texto");
            }
            return TextoExtraido.de(texto);

        } catch (IOException | RuntimeException fallo) {
            LOGGER.warn("No se pudo extraer texto de un DOCX: {}", fallo.getClass().getSimpleName());
            return TextoExtraido.noAnalizable("El documento no se pudo leer; puede estar dañado");
        }
    }
}
