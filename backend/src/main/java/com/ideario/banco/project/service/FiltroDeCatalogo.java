package com.ideario.banco.project.service;

import com.ideario.banco.project.domain.ProjectStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Lo que el catálogo de proyectos recorta.
 *
 * <p>Va en un objeto y no en nueve parámetros sueltos: media docena de {@code
 * Long} seguidos en una llamada se cruzan tarde o temprano, y el compilador no
 * dice nada porque todos son del mismo tipo. Por eso los dos recortes
 * jerárquicos —la zona y el origen académico— llegan además agrupados en su
 * propio tipo y no como identificadores sueltos.
 *
 * <p>Todos los recortes se suman: quien elija el Magdalena y la categoría de
 * medio ambiente ve los que cumplen las dos cosas. El buscador se suma también,
 * no sustituye a nada; además reordena el resultado por relevancia.
 *
 * @param estados estados admitidos; lista vacía es «sin filtro de estado». Es una
 *                lista y no un valor porque el catálogo de gestión enseña lo ya
 *                validado, que son dos estados a la vez: aprobado y publicado.
 * @param municipios zona ya resuelta a municipios. {@link Optional#empty()} es
 *                   «sin recorte de zona»; una lista vacía es «un recorte que no
 *                   abarca ningún municipio», como una región todavía cerrada, y
 *                   entonces el catálogo tiene que salir vacío. Confundir los dos
 *                   casos enseñaría el catálogo entero justo cuando se pide lo
 *                   contrario.
 * @param origen     de qué entidad, facultad, asignatura o grupo sale el
 *                   proyecto. Nunca nulo: la ausencia de recorte se dice con
 *                   {@link OrigenAcademico#cualquiera()}.
 * @param cargadoDesde instante que envía el cliente, no una fecha suelta: «los
 *                     últimos treinta días» depende del reloj de quien mira, y
 *                     resolverlo aquí obligaría a adivinar su huso.
 * @param texto      lo que se escribió en el buscador, sin normalizar. La
 *                   normalización es cosa de quien construye la consulta, que es
 *                   quien sabe contra qué forma va a comparar.
 */
public record FiltroDeCatalogo(
        List<ProjectStatus> estados,
        Long categoriaId,
        OrigenAcademico origen,
        String texto,
        Short ano,
        Instant cargadoDesde,
        Optional<List<Long>> municipios,
        /*
         * Naturaleza del proyecto: investigación, innovación, institucional,
         * emprendimiento o aula. Es un eje ORTOGONAL a la categoría —un proyecto
         * de innovación puede ser agropecuario— y por eso son dos campos y no
         * un desplegable único: fundirlos crearía combinaciones que no existen.
         */
        Long tipoId,
        /*
         * Las otras dos fechas del ciclo, además de la de carga.
         *
         * No son columnas de `projects`: se derivan del historial de estados, que
         * es donde consta cuándo se envió y cuándo se publicó. Filtrar por ellas
         * exige mirar ahí, y por eso no estaban.
         */
        Instant enviadoDesde,
        Instant publicadoDesde,
        /*
         * Objetivos de Desarrollo Sostenible declarados. Un proyecto entra si
         * declara ALGUNO de los pedidos, no todos: quien filtra por «3 y 4» busca
         * lo que toque salud o educación, no lo que toque ambas.
         *
         * Solo cuentan las contribuciones de la declaración VIGENTE. Una versión
         * reemplazada es histórico y hacerla contar traería proyectos por un ODS
         * que su autor ya retiró.
         */
        List<Integer> ods) {

    public FiltroDeCatalogo {
        municipios = municipios == null ? Optional.empty() : municipios;
        origen = origen == null ? OrigenAcademico.cualquiera() : origen;
        estados = estados == null ? List.of() : List.copyOf(estados);
        ods = ods == null ? List.of() : List.copyOf(ods);
    }

    /**
     * Constructor de compatibilidad para quien no recorta por los ejes nuevos.
     *
     * <p>Existe para no obligar a tocar los quince sitios que ya construyen un
     * filtro sin ellos. No es deuda: los ejes nuevos son opcionales por
     * definición y este constructor dice exactamente eso.
     */
    public FiltroDeCatalogo(
            List<ProjectStatus> estados,
            Long categoriaId,
            OrigenAcademico origen,
            String texto,
            Short ano,
            Instant cargadoDesde,
            Optional<List<Long>> municipios) {
        this(estados, categoriaId, origen, texto, ano, cargadoDesde, municipios,
                null, null, null, List.of());
    }
}
