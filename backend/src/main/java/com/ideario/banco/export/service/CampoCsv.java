package com.ideario.banco.export.service;

/**
 * Escritura de un campo CSV.
 *
 * <p>Resuelve dos cosas que se hacen mal casi siempre y que no son de formato,
 * sino de seguridad y de legibilidad:
 *
 * <ul>
 *   <li><strong>Inyección de fórmulas.</strong> Excel y LibreOffice ejecutan como
 *       fórmula toda celda que empiece por {@code =}, {@code +}, {@code -} o
 *       {@code @}. Un título que empiece así puede llamar a funciones externas
 *       en la máquina de quien abre el archivo. Se antepone un apóstrofo, que
 *       la hoja de cálculo interpreta como «esto es texto».</li>
 *   <li><strong>Comillas y separadores dentro del texto.</strong> Se entrecomilla
 *       el campo y se duplican las comillas internas, según RFC 4180.</li>
 * </ul>
 */
final class CampoCsv {

    /** Caracteres con los que una hoja de cálculo empieza a interpretar fórmula. */
    private static final String INICIOS_DE_FORMULA = "=+-@";

    private CampoCsv() {
    }

    static String escapar(String valor) {
        if (valor == null || valor.isEmpty()) {
            return "";
        }
        String texto = valor;
        if (INICIOS_DE_FORMULA.indexOf(texto.charAt(0)) >= 0) {
            texto = "'" + texto;
        }
        // El salto de línea dentro de una celda parte la fila al reimportar.
        texto = texto.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ');

        if (texto.indexOf(';') >= 0 || texto.indexOf('"') >= 0) {
            return '"' + texto.replace("\"", "\"\"") + '"';
        }
        return texto;
    }
}
