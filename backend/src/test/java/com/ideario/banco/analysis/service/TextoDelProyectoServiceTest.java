package com.ideario.banco.analysis.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.ideario.banco.analysis.repository.AttachmentExtractedTextRepository;
import com.ideario.banco.analysis.service.TextoDelProyectoService.DocumentoAnalizable;
import com.ideario.banco.shared.storage.AlmacenamientoObjetos;
import com.ideario.banco.support.IntegracionApiTest;
import com.ideario.banco.user.domain.RoleName;
import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.UUID;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** El texto del proyecto se extrae una vez y se reutiliza. */
class TextoDelProyectoServiceTest extends IntegracionApiTest {

    private static final String PASSWORD = "Adm1n.Ideario2026";
    private static final String AUTOR = "laura.meza@unimagdalena.edu.co";

    @Autowired
    private TextoDelProyectoService textoDelProyecto;

    @Autowired
    private AttachmentExtractedTextRepository textoRepository;

    @Autowired
    private AlmacenamientoObjetos almacenamiento;

    private long autorId;
    private long proyectoId;

    @BeforeEach
    void prepararDatos() {
        datos.limpiar();
        autorId = datos.crearUsuario(
                AUTOR, "Laura Meza", PASSWORD, RoleName.ESTUDIANTE, true, "aprobada");
        proyectoId = datos.crearProyecto("PRY-2026-0001", "Con adjuntos", autorId, "enviado");
    }

    @Test
    void reuneElTextoDeLosAdjuntosDelProyecto() throws Exception {
        adjuntar("informe.pdf", pdfCon("Planteamiento del problema del proyecto"));

        List<DocumentoAnalizable> documentos = textoDelProyecto.de(proyectoId);

        assertThat(documentos).hasSize(1);
        assertThat(documentos.getFirst().nombre()).isEqualTo("informe.pdf");
        assertThat(documentos.getFirst().texto().texto()).contains("Planteamiento del problema");
    }

    @Test
    void elTextoSeExtraeUnaVezYSeReutiliza() throws Exception {
        adjuntar("informe.pdf", pdfCon("Contenido del informe"));

        textoDelProyecto.de(proyectoId);
        textoDelProyecto.de(proyectoId);

        // Una sola fila: la segunda llamada leyó de la caché en vez de volver a
        // procesar el documento.
        assertThat(textoRepository.count()).isOne();
    }

    @Test
    void unAdjuntoNoAnalizableTambienSeCachea() {
        // Si no se guardara, cada reanálisis reintentaría leer el mismo archivo
        // ilegible una y otra vez.
        adjuntar("foto.jpg", new byte[] {1, 2, 3, 4});

        List<DocumentoAnalizable> documentos = textoDelProyecto.de(proyectoId);

        assertThat(documentos.getFirst().texto().analizable()).isFalse();
        assertThat(textoRepository.count()).isOne();
        assertThat(textoRepository.findAll().getFirst().getSkipReason()).isNotBlank();
    }

    @Test
    void unAdjuntoEliminadoNoAporta() throws Exception {
        long adjuntoId = adjuntar("informe.pdf", pdfCon("Contenido"));
        jdbcTemplate.update("""
                UPDATE attachments SET deleted_at = now(), deleted_by = ? WHERE id = ?
                """, autorId, adjuntoId);

        assertThat(textoDelProyecto.de(proyectoId)).isEmpty();
    }

    @Test
    void unComprimidoAportaElTextoDeLoQueLleva() throws Exception {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        try (java.util.zip.ZipOutputStream zip = new java.util.zip.ZipOutputStream(salida)) {
            zip.putNextEntry(new java.util.zip.ZipEntry("capitulo-uno.pdf"));
            zip.write(pdfCon("Metodología del estudio"));
            zip.closeEntry();
        }
        adjuntar("documentos.zip", salida.toByteArray());

        List<DocumentoAnalizable> documentos = textoDelProyecto.de(proyectoId);

        assertThat(documentos.getFirst().texto().analizable()).isTrue();
        // El nombre interno queda como encabezado para que el origen se pueda citar.
        assertThat(documentos.getFirst().texto().texto())
                .contains("capitulo-uno.pdf")
                .contains("Metodología del estudio");
    }

    @Test
    void unComprimidoRechazadoQuedaComoNoAnalizableConSuMotivo() throws Exception {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        try (java.util.zip.ZipOutputStream zip = new java.util.zip.ZipOutputStream(salida)) {
            zip.putNextEntry(new java.util.zip.ZipEntry("../fuera.pdf"));
            zip.write("x".getBytes());
            zip.closeEntry();
        }
        adjuntar("malicioso.zip", salida.toByteArray());

        List<DocumentoAnalizable> documentos = textoDelProyecto.de(proyectoId);

        assertThat(documentos.getFirst().texto().analizable()).isFalse();
        assertThat(documentos.getFirst().texto().motivoDeDescarte()).contains("ruta");
    }

    // ----- Utilidades --------------------------------------------------------

    private long adjuntar(String nombre, byte[] contenido) {
        String clave = UUID.randomUUID().toString();
        almacenamiento.guardar(clave, contenido, "application/octet-stream");
        return jdbcTemplate.queryForObject("""
                INSERT INTO attachments (project_id, uploaded_by, original_name, stored_name,
                                         content_type, size, is_public, created_at, updated_at)
                VALUES (?, ?, ?, ?, 'application/octet-stream', ?, FALSE, now(), now())
                RETURNING id
                """, Long.class, proyectoId, autorId, nombre, clave, contenido.length);
    }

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
            ByteArrayOutputStream salida = new ByteArrayOutputStream();
            documento.save(salida);
            return salida.toByteArray();
        }
    }
}
