package com.ideario.banco.analysis.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;

/**
 * Apertura de comprimidos, que es donde llega contenido hostil.
 *
 * <p>{@code java.util.zip} no protege por sí solo: descomprime sin mirar ratio
 * ni tamaño. Todas las defensas de aquí son explícitas y siguen la regla
 * IDS04-J del CERT.
 */
class AperturaSeguraDeComprimidosTest {

    private final AperturaSeguraDeComprimidos apertura = new AperturaSeguraDeComprimidos(
            new LimitesDeExtraccion(
                    /* maxBytesPorDocumento */ 1_000_000,
                    /* maxPaginas */ 200,
                    /* maxEntradasDelComprimido */ 5,
                    /* ratioMaximoDeCompresion */ 100,
                    /* maxBytesDescomprimidos */ 2_000_000,
                    java.time.Duration.ofSeconds(10)));

    @Test
    void unComprimidoNormalSeAbre() throws Exception {
        byte[] zip = comprimidoCon(
                entrada("informe.pdf", "contenido del informe".getBytes()),
                entrada("anexo.docx", "contenido del anexo".getBytes()));

        List<DocumentoDelComprimido> documentos = apertura.abrir(zip);

        assertThat(documentos).hasSize(2);
        assertThat(documentos.getFirst().nombre()).isEqualTo("informe.pdf");
    }

    @Test
    void unaBombaDeDescompresionSeRechazaSinAgotarMemoria() throws Exception {
        // Diez megas de ceros comprimen a unos pocos kilobytes: es exactamente
        // el patrón de una bomba, en pequeño y sin peligro real para la prueba.
        byte[] zip = comprimidoCon(entrada("bomba.pdf", new byte[10_000_000]));
        assertThat(zip.length).as("el comprimido es diminuto, como toda bomba").isLessThan(50_000);

        // Corta por tamaño mientras lee, antes de llegar a comprobar el ratio.
        // Ese orden es el que importa: la bomba nunca se materializa en memoria.
        assertThatThrownBy(() -> apertura.abrir(zip))
                .isInstanceOf(ComprimidoRechazadoException.class)
                .hasMessageContaining("tamaño");
    }

    @Test
    void unaEntradaConRatioAnomaloSeRechazaAunqueQuepaEnElTope() throws Exception {
        // Cabe de sobra en el tope por documento, así que el corte por tamaño no
        // salta: aquí el que trabaja es el control de ratio, que es la segunda
        // red para lo que se cuela por debajo del tope.
        byte[] zip = comprimidoCon(entrada("sospechoso.pdf", new byte[900_000]));

        assertThatThrownBy(() -> apertura.abrir(zip))
                .isInstanceOf(ComprimidoRechazadoException.class)
                .hasMessageContaining("compresión");
    }

    @Test
    void unaRutaConDosPuntosSeRechaza() throws Exception {
        byte[] zip = comprimidoCon(entrada("../../etc/passwd", "x".getBytes()));

        assertThatThrownBy(() -> apertura.abrir(zip))
                .isInstanceOf(ComprimidoRechazadoException.class)
                .hasMessageContaining("ruta");
    }

    @Test
    void unaRutaAbsolutaSeRechaza() throws Exception {
        byte[] zip = comprimidoCon(entrada("/etc/passwd", "x".getBytes()));

        assertThatThrownBy(() -> apertura.abrir(zip))
                .isInstanceOf(ComprimidoRechazadoException.class)
                .hasMessageContaining("ruta");
    }

    @Test
    void unaRutaAbsolutaDeWindowsSeRechaza() throws Exception {
        byte[] zip = comprimidoCon(entrada("C:\\Windows\\system32\\config", "x".getBytes()));

        assertThatThrownBy(() -> apertura.abrir(zip))
                .isInstanceOf(ComprimidoRechazadoException.class)
                .hasMessageContaining("ruta");
    }

    @Test
    void demasiadasEntradasSeRechazan() throws Exception {
        byte[] zip = comprimidoCon(
                entrada("a.pdf", "a".getBytes()), entrada("b.pdf", "b".getBytes()),
                entrada("c.pdf", "c".getBytes()), entrada("d.pdf", "d".getBytes()),
                entrada("e.pdf", "e".getBytes()), entrada("f.pdf", "f".getBytes()));

        assertThatThrownBy(() -> apertura.abrir(zip))
                .isInstanceOf(ComprimidoRechazadoException.class)
                .hasMessageContaining("entradas");
    }

    @Test
    void unComprimidoDentroDeOtroSeRechaza() throws Exception {
        // Anidar es la vía del 42.zip. No se desciende: un comprimido dentro de
        // otro no es un documento de proyecto, y permitirlo abre la puerta a la
        // bomba por profundidad.
        byte[] interno = comprimidoCon(entrada("dentro.pdf", "x".getBytes()));
        byte[] zip = comprimidoCon(entrada("anidado.zip", interno));

        assertThatThrownBy(() -> apertura.abrir(zip))
                .isInstanceOf(ComprimidoRechazadoException.class)
                .hasMessageContaining("anidado");
    }

    @Test
    void elTotalDescomprimidoSeAcota() throws Exception {
        // Cada entrada pasa el ratio, pero juntas superan el tope global. Sin
        // este control, muchas entradas medianas logran lo mismo que una bomba.
        byte[] contenido = ruidoDe(900_000);
        byte[] zip = comprimidoCon(
                entrada("uno.pdf", contenido),
                entrada("dos.pdf", contenido),
                entrada("tres.pdf", contenido));

        assertThatThrownBy(() -> apertura.abrir(zip))
                .isInstanceOf(ComprimidoRechazadoException.class)
                .hasMessageContaining("tamaño");
    }

    @Test
    void lasCarpetasSeIgnoranSinContarComoEntradas() throws Exception {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(salida)) {
            zip.putNextEntry(new ZipEntry("documentos/"));
            zip.closeEntry();
            zip.putNextEntry(new ZipEntry("documentos/informe.pdf"));
            zip.write("contenido".getBytes());
            zip.closeEntry();
        }

        List<DocumentoDelComprimido> documentos = apertura.abrir(salida.toByteArray());

        assertThat(documentos).hasSize(1);
        assertThat(documentos.getFirst().nombre()).isEqualTo("documentos/informe.pdf");
    }

    // ----- Utilidades --------------------------------------------------------

    private record Entrada(String nombre, byte[] contenido) {
    }

    private static Entrada entrada(String nombre, byte[] contenido) {
        return new Entrada(nombre, contenido);
    }

    private static byte[] comprimidoCon(Entrada... entradas) throws Exception {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(salida)) {
            for (Entrada entrada : entradas) {
                zip.putNextEntry(new ZipEntry(entrada.nombre()));
                zip.write(entrada.contenido());
                zip.closeEntry();
            }
        }
        return salida.toByteArray();
    }

    /** Datos poco comprimibles, para superar el tope de tamaño sin el de ratio. */
    private static byte[] ruidoDe(int bytes) {
        byte[] datos = new byte[bytes];
        new java.util.Random(42).nextBytes(datos);
        return datos;
    }
}
