package com.ideario.banco.demo;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Genera un PDF 1.4 mínimo pero completo: cabecera, catálogo, página, fuente,
 * flujo de contenido, tabla de referencias cruzadas y tráiler.
 *
 * <p>Se construye a mano en lugar de añadir una librería porque el documento
 * solo necesita ser válido y abrible. Lo importante es que lo sea de verdad:
 * la validación por <em>magic bytes</em> de la siguiente tarea comprueba la
 * cabecera {@code %PDF-}, y un archivo vacío o un texto renombrado la fallaría.
 */
final class GeneradorDePdf {

    private static final String SALTO = "\n";

    private GeneradorDePdf() {
    }

    static byte[] documento(String titulo, List<String> parrafos) {
        byte[] contenido = flujoDeContenido(titulo, parrafos);

        List<byte[]> objetos = List.of(
                objeto(1, "<< /Type /Catalog /Pages 2 0 R >>"),
                objeto(2, "<< /Type /Pages /Kids [3 0 R] /Count 1 >>"),
                objeto(3, "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842]"
                        + " /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>"),
                objeto(4, "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica"
                        + " /Encoding /WinAnsiEncoding >>"),
                objetoConFlujo(5, contenido));

        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        List<Integer> desplazamientos = new ArrayList<>();

        escribir(salida, "%PDF-1.4" + SALTO);
        // Comentario con bytes altos: marca el archivo como binario para las
        // herramientas que deciden si transferirlo en modo texto.
        salida.write(new byte[] {'%', (byte) 0xE2, (byte) 0xE3, (byte) 0xCF, (byte) 0xD3, '\n'}, 0, 6);

        for (byte[] objeto : objetos) {
            desplazamientos.add(salida.size());
            salida.write(objeto, 0, objeto.length);
        }

        int desplazamientoTablaXref = salida.size();
        escribir(salida, "xref" + SALTO);
        escribir(salida, "0 " + (objetos.size() + 1) + SALTO);
        // Cada entrada mide exactamente 20 bytes; un lector estricto se apoya en
        // ese ancho fijo para localizar los objetos por índice.
        escribir(salida, "0000000000 65535 f " + SALTO);
        for (int desplazamiento : desplazamientos) {
            escribir(salida, String.format("%010d 00000 n ", desplazamiento) + SALTO);
        }

        escribir(salida, "trailer" + SALTO);
        escribir(salida, "<< /Size " + (objetos.size() + 1) + " /Root 1 0 R >>" + SALTO);
        escribir(salida, "startxref" + SALTO);
        escribir(salida, desplazamientoTablaXref + SALTO);
        escribir(salida, "%%EOF" + SALTO);

        return salida.toByteArray();
    }

    private static byte[] flujoDeContenido(String titulo, List<String> parrafos) {
        StringBuilder contenido = new StringBuilder();
        contenido.append("BT").append(SALTO)
                .append("/F1 15 Tf").append(SALTO)
                .append("20 TL").append(SALTO)
                .append("56 780 Td").append(SALTO)
                .append('(').append(escapar(titulo)).append(") Tj").append(SALTO)
                .append("T*").append(SALTO)
                .append("/F1 11 Tf").append(SALTO)
                .append("T*").append(SALTO);

        for (String parrafo : parrafos) {
            for (String linea : dividirEnLineas(parrafo)) {
                contenido.append('(').append(escapar(linea)).append(") Tj").append(SALTO)
                        .append("T*").append(SALTO);
            }
            contenido.append("T*").append(SALTO);
        }
        contenido.append("ET").append(SALTO);
        return contenido.toString().getBytes(StandardCharsets.ISO_8859_1);
    }

    /** Helvetica de 11 puntos en A4 admite unos 95 caracteres por línea. */
    private static List<String> dividirEnLineas(String parrafo) {
        List<String> lineas = new ArrayList<>();
        StringBuilder actual = new StringBuilder();
        for (String palabra : parrafo.split("\\s+")) {
            if (actual.length() + palabra.length() + 1 > 95) {
                lineas.add(actual.toString());
                actual.setLength(0);
            }
            if (!actual.isEmpty()) {
                actual.append(' ');
            }
            actual.append(palabra);
        }
        if (!actual.isEmpty()) {
            lineas.add(actual.toString());
        }
        return lineas;
    }

    /** En una cadena PDF, `\`, `(` y `)` deben escaparse o el flujo se rompe. */
    private static String escapar(String texto) {
        return texto
                .replace("\\", "\\\\")
                .replace("(", "\\(")
                .replace(")", "\\)");
    }

    private static byte[] objeto(int numero, String cuerpo) {
        return (numero + " 0 obj" + SALTO + cuerpo + SALTO + "endobj" + SALTO)
                .getBytes(StandardCharsets.ISO_8859_1);
    }

    private static byte[] objetoConFlujo(int numero, byte[] flujo) {
        ByteArrayOutputStream objeto = new ByteArrayOutputStream();
        escribir(objeto, numero + " 0 obj" + SALTO + "<< /Length " + flujo.length + " >>" + SALTO
                + "stream" + SALTO);
        objeto.write(flujo, 0, flujo.length);
        escribir(objeto, "endstream" + SALTO + "endobj" + SALTO);
        return objeto.toByteArray();
    }

    private static void escribir(ByteArrayOutputStream salida, String texto) {
        byte[] bytes = texto.getBytes(StandardCharsets.ISO_8859_1);
        salida.write(bytes, 0, bytes.length);
    }
}
