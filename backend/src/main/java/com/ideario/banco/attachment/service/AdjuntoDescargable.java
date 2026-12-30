package com.ideario.banco.attachment.service;

import java.io.InputStream;

/**
 * Adjunto listo para servir. El flujo llega abierto y lo cierra quien escribe
 * la respuesta: cargar el archivo entero en memoria para devolverlo haría que
 * veinte descargas simultáneas de 20 MB tumbaran el proceso.
 */
public record AdjuntoDescargable(
        InputStream contenido, String nombreDescarga, String contentType, long tamano) {
}
