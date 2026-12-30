package com.ideario.banco.shared.search;

import com.ideario.banco.shared.text.TextoNormalizado;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Buscar por un término sobre varios campos, y ordenar el resultado por cuál de
 * ellos casó.
 *
 * <p><strong>El problema que resuelve.</strong> Escribir «Santa Marta» en el
 * catálogo tiene que devolver primero los proyectos <em>de</em> Santa Marta, y
 * solo después aquel cuyo resumen menciona Santa Marta de pasada. Un {@code
 * LIKE} sobre varias columnas unidas por {@code OR} encuentra los dos, pero los
 * devuelve mezclados por fecha, y entonces el proyecto que menciona la ciudad en
 * el párrafo doce puede salir por encima del que se hizo allí. La lista de
 * resultados es correcta y aun así inútil.
 *
 * <p><strong>Cómo lo resuelve.</strong> Los campos llegan <em>ordenados por
 * importancia</em> y cada uno ocupa un escalón. La misma lista genera dos cosas:
 * la condición que recorta —la unión de todos— y una expresión {@code CASE} que
 * devuelve el escalón del primer campo que casó. Ordenar por esa expresión
 * ordena por relevancia.
 *
 * <p><strong>Por qué la escalera la pone quien llama.</strong> Cada catálogo
 * tiene la suya: en el de gestión manda la taxonomía de la plataforma
 * —dónde se aplica, de qué entidad sale—, y en un repositorio público de
 * consulta mandaría el título. Esta clase no sabe cuál es la buena; sabe
 * convertir una escalera en SQL.
 *
 * <p>Es inmutable y no toca la base: solo produce texto SQL y la lista de
 * argumentos que lo acompaña, en el mismo orden. Quien la use es responsable de
 * concatenar los fragmentos donde toca y de añadir los argumentos en el mismo
 * orden en que aparecen los fragmentos en la consulta.
 */
public final class RelevanciaDeBusqueda {

    /**
     * Escalón de lo que no casó con nada. No se llega a usar —la condición ya
     * excluye esas filas— pero un {@code CASE} sin {@code ELSE} devuelve nulo, y
     * un nulo en un {@code ORDER BY} se va al final o al principio según la
     * dirección, que es justo la clase de detalle que se descubre en producción.
     */
    private static final int SIN_COINCIDENCIA = 9999;

    /**
     * El carácter de escape del {@code LIKE}. Sin él, buscar «100%» pediría
     * «cualquier cosa que empiece por 100» y buscar «_» lo devolvería todo.
     */
    private static final char ESCAPE = '\\';

    private final String termino;
    private final List<CampoBuscable> campos;

    private RelevanciaDeBusqueda(String termino, List<CampoBuscable> campos) {
        this.termino = termino;
        this.campos = campos;
    }

    /**
     * @param texto  lo que escribió quien busca, tal cual. Se normaliza aquí.
     * @param campos escalera de campos, del más relevante al menos
     * @return una relevancia {@link #vacia()} si no hay término o no hay campos
     */
    public static RelevanciaDeBusqueda de(String texto, List<CampoBuscable> campos) {
        String normalizado = texto == null ? null : TextoNormalizado.de(texto.strip());
        if (normalizado == null || normalizado.isBlank() || campos == null || campos.isEmpty()) {
            return new RelevanciaDeBusqueda(null, List.of());
        }
        return new RelevanciaDeBusqueda(normalizado, List.copyOf(campos));
    }

    /**
     * Sin término no hay ni recorte ni reordenación, y la consulta tiene que
     * quedar <em>exactamente</em> como estaba: añadir un {@code CASE} constante
     * al {@code ORDER BY} de todas las páginas del catálogo cambiaría el plan
     * de la consulta más frecuente del panel para no ordenar por nada.
     */
    public boolean vacia() {
        return termino == null;
    }

    /**
     * Condición que recorta, entre paréntesis y lista para pegar detrás de un
     * {@code AND}. Nunca se llama con {@link #vacia()}.
     */
    public String condicion() {
        exigirTermino();
        return campos.stream()
                .map(RelevanciaDeBusqueda::comparacion)
                .collect(Collectors.joining(" OR ", "(", ")"));
    }

    /**
     * Expresión que devuelve el escalón del primer campo que casó, para el
     * {@code ORDER BY}. Ascendente: cero es lo más relevante.
     *
     * <p>El {@code CASE} evalúa sus ramas en orden y se queda con la primera que
     * es cierta, así que el orden de la escalera <em>es</em> la prioridad. Un
     * proyecto puede casar por cinco campos a la vez y solo cuenta el mejor.
     */
    public String expresionDeOrden() {
        exigirTermino();
        StringBuilder expresion = new StringBuilder("CASE");
        for (int escalon = 0; escalon < campos.size(); escalon++) {
            expresion.append(" WHEN ")
                    .append(comparacion(campos.get(escalon)))
                    .append(" THEN ")
                    .append(escalon);
        }
        return expresion.append(" ELSE ").append(SIN_COINCIDENCIA).append(" END").toString();
    }

    /**
     * Los argumentos de un fragmento, en el orden en que aparecen sus
     * interrogantes. La condición y el orden repiten la misma comparación, así
     * que cada uno necesita su propia copia de esta lista: quien use los dos
     * fragmentos añade los argumentos dos veces, en el orden en que los
     * fragmentos aparecen en la consulta.
     */
    public List<Object> argumentos() {
        exigirTermino();
        List<Object> valores = new ArrayList<>(campos.size());
        for (CampoBuscable campo : campos) {
            valores.add(switch (campo.coincidencia()) {
                case EXACTA -> termino;
                case EMPIEZA -> escapado() + "%";
                case CONTIENE -> "%" + escapado() + "%";
            });
        }
        return valores;
    }

    private static String comparacion(CampoBuscable campo) {
        String normalizada = "ideario_normaliza(" + campo.columna() + ")";
        return switch (campo.coincidencia()) {
            case EXACTA -> normalizada + " = ?";
            // El ESCAPE va explícito aunque la barra sea ya el valor por defecto
            // en PostgreSQL: es una opción de configuración del servidor, y
            // depender de ella deja el buscador a merced de un ajuste que nadie
            // relaciona con esto.
            case EMPIEZA, CONTIENE -> normalizada + " LIKE ? ESCAPE '" + ESCAPE + "'";
        };
    }

    /** La barra primero: si no, escaparía las barras que acaba de escribir. */
    private String escapado() {
        return termino
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }

    private void exigirTermino() {
        if (vacia()) {
            throw new IllegalStateException("No hay término de búsqueda que aplicar");
        }
    }
}
