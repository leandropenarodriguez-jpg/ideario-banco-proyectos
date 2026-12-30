package com.ideario.banco.analysis.service;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Abre un comprimido sin dejar que decida cuánto va a costar abrirlo.
 *
 * <p>{@code java.util.zip} descomprime sin mirar ratio ni tamaño, así que todas
 * las defensas son explícitas y siguen la regla IDS04-J del CERT:
 *
 * <ul>
 *   <li>Se cuenta lo descomprimido <strong>mientras</strong> se lee y se corta
 *       al pasarse. Fiarse de {@code ZipEntry.getSize()} no vale: lo escribe
 *       quien hizo el archivo y puede mentir.</li>
 *   <li>Ratio por entrada y tope global, porque el ratio solo se esquiva
 *       repartiendo la carga en muchas entradas.</li>
 *   <li>Rutas con {@code ..} o absolutas se rechazan sin abrirlas.</li>
 *   <li>No se desciende a comprimidos anidados, que es la vía del 42.zip.</li>
 * </ul>
 */
public class AperturaSeguraDeComprimidos {

    /** Lo que se lee de golpe; no tiene que ver con los topes. */
    private static final int TAMANO_DEL_BUFER = 8192;

    private final LimitesDeExtraccion limites;

    public AperturaSeguraDeComprimidos(LimitesDeExtraccion limites) {
        this.limites = limites;
    }

    public List<DocumentoDelComprimido> abrir(byte[] comprimido) {
        List<DocumentoDelComprimido> documentos = new ArrayList<>();
        long totalDescomprimido = 0;

        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(comprimido))) {
            ZipEntry entrada;
            while ((entrada = zip.getNextEntry()) != null) {
                if (entrada.isDirectory()) {
                    continue;
                }
                exigirRutaSegura(entrada.getName());
                exigirQueNoSeaOtroComprimido(entrada.getName());

                if (documentos.size() >= limites.maxEntradasDelComprimido()) {
                    throw new ComprimidoRechazadoException(
                            "El comprimido tiene demasiadas entradas para analizarlo");
                }

                byte[] contenido = leerConTope(zip, totalDescomprimido);
                totalDescomprimido += contenido.length;

                exigirRatioRazonable(entrada.getCompressedSize(), contenido.length);
                documentos.add(new DocumentoDelComprimido(entrada.getName(), contenido));
            }
        } catch (IOException fallo) {
            throw new ComprimidoRechazadoException(
                    "El comprimido no se pudo leer; puede estar dañado");
        }
        return documentos;
    }

    /**
     * Lee la entrada contando lo que sale, no lo que el archivo dice que va a
     * salir. Corta en cuanto se pasa, así que una bomba no llega a
     * materializarse en memoria.
     */
    private byte[] leerConTope(ZipInputStream zip, long yaDescomprimido) throws IOException {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        byte[] bufer = new byte[TAMANO_DEL_BUFER];
        long escritos = 0;
        int leidos;

        while ((leidos = zip.read(bufer)) > 0) {
            escritos += leidos;
            if (escritos > limites.maxBytesPorDocumento()) {
                throw new ComprimidoRechazadoException(
                        "Un documento del comprimido supera el tamaño admitido");
            }
            if (yaDescomprimido + escritos > limites.maxBytesDescomprimidos()) {
                throw new ComprimidoRechazadoException(
                        "El comprimido supera el tamaño total admitido al descomprimirse");
            }
            salida.write(bufer, 0, leidos);
        }
        return salida.toByteArray();
    }

    /**
     * El tamaño comprimido llega a cero en algunos flujos; cuando no se conoce
     * no se puede calcular ratio y el tope de tamaño ya cubrió el caso.
     */
    private void exigirRatioRazonable(long comprimido, long descomprimido) {
        if (comprimido <= 0) {
            return;
        }
        if (descomprimido / comprimido > limites.ratioMaximoDeCompresion()) {
            throw new ComprimidoRechazadoException(
                    "El comprimido tiene una relación de compresión anómala y no se abre");
        }
    }

    /** Ni escapar del destino ni escribir en una ruta elegida por el archivo. */
    private static void exigirRutaSegura(String nombre) {
        String normalizado = nombre.replace('\\', '/');
        boolean escapa = normalizado.contains("../") || normalizado.equals("..");
        boolean esAbsoluta = normalizado.startsWith("/")
                || normalizado.matches("^[A-Za-z]:/.*");

        if (escapa || esAbsoluta) {
            throw new ComprimidoRechazadoException(
                    "El comprimido contiene una ruta no admitida");
        }
    }

    private static void exigirQueNoSeaOtroComprimido(String nombre) {
        if (nombre.toLowerCase(Locale.ROOT).endsWith(".zip")) {
            throw new ComprimidoRechazadoException(
                    "El comprimido contiene otro comprimido anidado, que no se abre");
        }
    }
}
