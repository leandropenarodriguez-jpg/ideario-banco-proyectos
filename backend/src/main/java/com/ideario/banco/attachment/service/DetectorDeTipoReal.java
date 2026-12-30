package com.ideario.banco.attachment.service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Optional;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.apache.poi.poifs.filesystem.POIFSFileSystem;

/**
 * Tipo real del archivo a partir de sus bytes.
 *
 * <p>Ni la extensión ni el {@code Content-Type} sirven: los dos los escribe el
 * cliente, así que un ejecutable renombrado a {@code .pdf} pasaría cualquier
 * comprobación basada en ellos. Aquí se lee la firma del contenido.
 *
 * <p>Lista blanca de la ficha §7.2-E: PDF, DOC, DOCX, JPG/JPEG y PNG.
 */
public final class DetectorDeTipoReal {

    private static final byte[] FIRMA_PDF = {0x25, 0x50, 0x44, 0x46};
    private static final byte[] FIRMA_PNG = {
        (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
    private static final byte[] FIRMA_JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    /** Contenedor OLE2, que es lo que es un .doc de Word 97-2003. */
    private static final byte[] FIRMA_OLE2 = {
        (byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0, (byte) 0xA1, (byte) 0xB1, 0x1A, (byte) 0xE1};
    private static final byte[] FIRMA_ZIP = {0x50, 0x4B, 0x03, 0x04};

    private DetectorDeTipoReal() {
    }

    /**
     * @return el tipo MIME verificado, o vacío si el contenido no es ninguno de
     *         los permitidos
     */
    public static Optional<String> detectar(byte[] contenido) {
        if (contenido == null || contenido.length == 0) {
            return Optional.empty();
        }
        if (empiezaCon(contenido, FIRMA_PDF)) {
            return Optional.of("application/pdf");
        }
        if (empiezaCon(contenido, FIRMA_PNG)) {
            return Optional.of("image/png");
        }
        if (empiezaCon(contenido, FIRMA_JPEG)) {
            return Optional.of("image/jpeg");
        }
        if (empiezaCon(contenido, FIRMA_OLE2)) {
            return detectarOle2(contenido);
        }
        // Un .docx, .xlsx o .pptx es un ZIP, así que la firma sola no distingue un documento
        // de un comprimido cualquiera: hay que mirar dentro y exigir las entradas que define OOXML.
        if (empiezaCon(contenido, FIRMA_ZIP)) {
            return detectarOoxml(contenido);
        }
        return Optional.empty();
    }

    private static Optional<String> detectarOle2(byte[] contenido) {
        try (POIFSFileSystem fs = new POIFSFileSystem(new ByteArrayInputStream(contenido))) {
            if (fs.getRoot().hasEntry("Workbook")) {
                return Optional.of("application/vnd.ms-excel");
            } else if (fs.getRoot().hasEntry("WordDocument")) {
                return Optional.of("application/msword");
            } else if (fs.getRoot().hasEntry("PowerPoint Document")) {
                return Optional.of("application/vnd.ms-powerpoint");
            }
        } catch (IOException ignorado) {
            // Si el contenedor OLE2 no se puede leer, se rechaza.
        }
        return Optional.empty();
    }

    private static Optional<String> detectarOoxml(byte[] contenido) {
        boolean tieneTiposDeContenido = false;
        boolean tieneCuerpoDeWord = false;
        boolean tieneCuerpoDeExcel = false;
        boolean tieneCuerpoDePpt = false;

        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(contenido))) {
            ZipEntry entrada;
            while ((entrada = zip.getNextEntry()) != null) {
                String nombre = entrada.getName();
                if ("[Content_Types].xml".equals(nombre)) {
                    tieneTiposDeContenido = true;
                } else if (nombre.startsWith("word/")) {
                    tieneCuerpoDeWord = true;
                } else if (nombre.startsWith("xl/")) {
                    tieneCuerpoDeExcel = true;
                } else if (nombre.startsWith("ppt/")) {
                    tieneCuerpoDePpt = true;
                }

                if (tieneTiposDeContenido) {
                    if (tieneCuerpoDeWord) {
                        return Optional.of("application/vnd.openxmlformats-officedocument.wordprocessingml.document");
                    } else if (tieneCuerpoDeExcel) {
                        return Optional.of("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
                    } else if (tieneCuerpoDePpt) {
                        return Optional.of("application/vnd.openxmlformats-officedocument.presentationml.presentation");
                    }
                }
            }
        } catch (IOException comprimidoIlegible) {
            return Optional.empty();
        }
        return Optional.empty();
    }



    private static boolean empiezaCon(byte[] contenido, byte[] firma) {
        if (contenido.length < firma.length) {
            return false;
        }
        for (int posicion = 0; posicion < firma.length; posicion++) {
            if (contenido[posicion] != firma[posicion]) {
                return false;
            }
        }
        return true;
    }
}
