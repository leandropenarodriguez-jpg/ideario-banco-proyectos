package com.ideario.banco.shared.text;

import java.util.Locale;

/**
 * La misma normalización que aplica {@code ideario_normaliza(text)} en la base,
 * escrita en Java.
 *
 * <p><strong>Por qué existe dos veces.</strong> La comparación ocurre en SQL, y
 * para que un índice sirva el patrón del {@code LIKE} tiene que llegar ya
 * normalizado desde fuera: si se normalizara el término dentro de la consulta,
 * PostgreSQL dejaría de poder extraer el prefijo y el índice no entraría. Así
 * que el término lo normaliza el cliente y la columna la normaliza la base, y
 * las dos formas tienen que dar exactamente lo mismo.
 *
 * <p>Que estén duplicadas es una deuda con nombre: si divergen, el buscador no
 * falla con un error, simplemente deja de encontrar cosas, que es mucho peor.
 * Por eso hay una prueba que compara las dos implementaciones carácter a
 * carácter contra la base real; ese test es la razón por la que esta clase se
 * puede tocar sin miedo.
 *
 * @see <a href="file:../../../../../resources/db/migration/V20__busqueda_normalizada_de_proyectos.sql">V20</a>
 */
public final class TextoNormalizado {

    /**
     * Las dos cajas y no solo la minúscula, por el mismo motivo que en la
     * migración: minusculizar primero solo pliega los acentuados si la
     * intercalación es consciente del idioma.
     */
    private static final String ACENTUADAS =
            "áàäâãéèëêíìïîóòöôõúùüûñçÁÀÄÂÃÉÈËÊÍÌÏÎÓÒÖÔÕÚÙÜÛÑÇ";
    private static final String LLANAS =
            "aaaaaeeeeiiiiooooouuuuncaaaaaeeeeiiiiooooouuuunc";

    static {
        // Un mapa descuadrado traduciría letras a la que no toca en silencio.
        if (ACENTUADAS.length() != LLANAS.length()) {
            throw new IllegalStateException("El mapa de acentos está descuadrado");
        }
    }

    private TextoNormalizado() {
    }

    /** Minúsculas y sin tildes. {@code null} entra y sale igual. */
    public static String de(String texto) {
        if (texto == null) {
            return null;
        }
        StringBuilder salida = new StringBuilder(texto.length());
        for (int posicion = 0; posicion < texto.length(); posicion++) {
            char letra = texto.charAt(posicion);
            int enElMapa = ACENTUADAS.indexOf(letra);
            salida.append(enElMapa < 0 ? letra : LLANAS.charAt(enElMapa));
        }
        // ROOT y no la del sistema: con la turca, `I` baja a `ı` y el servidor
        // encontraría cosas distintas según dónde esté arrancado.
        return salida.toString().toLowerCase(Locale.ROOT);
    }
}
