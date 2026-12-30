package com.ideario.banco.attachment.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.apache.poi.poifs.filesystem.POIFSFileSystem;
import org.junit.jupiter.api.Test;

class DetectorDeTipoRealTest {

    @Test
    void reconoceLosTiposPermitidos() {
        assertThat(DetectorDeTipoReal.detectar("%PDF-1.7\n…".getBytes(StandardCharsets.ISO_8859_1)))
                .contains("application/pdf");
        assertThat(DetectorDeTipoReal.detectar(new byte[] {
                (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00}))
                .contains("image/png");
        assertThat(DetectorDeTipoReal.detectar(new byte[] {
                (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00}))
                .contains("image/jpeg");
    }

    @Test
    void unExcelOle2SeAcepta() throws IOException {
        try (POIFSFileSystem fs = new POIFSFileSystem()) {
            fs.createDocument(new java.io.ByteArrayInputStream(new byte[0]), "Workbook");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            fs.writeFilesystem(out);
            assertThat(DetectorDeTipoReal.detectar(out.toByteArray()))
                    .contains("application/vnd.ms-excel");
        }
    }

    /** El caso que motiva todo esto: la extensión la escribe el atacante. */
    @Test
    void unEjecutableRenombradoNoPasa() {
        byte[] exe = {0x4D, 0x5A, (byte) 0x90, 0x00, 0x03, 0x00, 0x00, 0x00};

        assertThat(DetectorDeTipoReal.detectar(exe)).isEmpty();
    }

    @Test
    void unTextoPlanoNoPasa() {
        assertThat(DetectorDeTipoReal.detectar("no soy un pdf".getBytes(StandardCharsets.UTF_8)))
                .isEmpty();
    }

    @Test
    void unDocxRealSeAcepta() throws IOException {
        assertThat(DetectorDeTipoReal.detectar(
                zipCon("[Content_Types].xml", "word/document.xml")))
                .contains("application/vnd.openxmlformats-officedocument.wordprocessingml.document");
    }

    @Test
    void unXlsxRealSeAcepta() throws IOException {
        assertThat(DetectorDeTipoReal.detectar(
                zipCon("[Content_Types].xml", "xl/workbook.xml")))
                .contains("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
    }

    @Test
    void unPptxRealSeAcepta() throws IOException {
        assertThat(DetectorDeTipoReal.detectar(
                zipCon("[Content_Types].xml", "ppt/presentation.xml")))
                .contains("application/vnd.openxmlformats-officedocument.presentationml.presentation");
    }

    /** Un ZIP cualquiera comparte la firma de un .docx pero no es un documento. */
    @Test
    void unZipQueNoEsDocxSeRechaza() throws IOException {
        assertThat(DetectorDeTipoReal.detectar(zipCon("cualquier/cosa.txt"))).isEmpty();
    }

    @Test
    void unContenidoVacioSeRechaza() {
        assertThat(DetectorDeTipoReal.detectar(new byte[0])).isEmpty();
        assertThat(DetectorDeTipoReal.detectar(null)).isEmpty();
    }

    private static byte[] zipCon(String... entradas) throws IOException {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(salida)) {
            for (String entrada : entradas) {
                zip.putNextEntry(new ZipEntry(entrada));
                zip.write("contenido".getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        }
        return salida.toByteArray();
    }
}
