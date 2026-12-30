package com.ideario.banco.territorial.repository;

import com.ideario.banco.territorial.domain.AlcanceTerritorial;
import com.ideario.banco.territorial.domain.TipoFiltroTerritorial;
import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class MapaTerritorialRepository {

    private final JdbcTemplate jdbcTemplate;

    public MapaTerritorialRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public ProyeccionTerritorial.Cobertura cobertura(
            AlcanceTerritorial alcance, FiltroTerritorial filtro) {
        List<Object> argumentos = new ArrayList<>();
        String consulta = """
                WITH proyectos_filtrados AS (
                    SELECT proyecto.id AS proyecto_id,
                           ubicacion.municipality_id
                    FROM territorial_project_read proyecto
                    LEFT JOIN territorial_project_location_read ubicacion
                      ON ubicacion.project_id = proyecto.id
                    WHERE
                """ + ConsultaTerritorialSql.visibilidad(alcance, argumentos)
                + ConsultaTerritorialSql.filtrosPorUbicacion(filtro, argumentos) + """
                )
                SELECT COUNT(DISTINCT proyecto_id) AS proyectos_visibles,
                       COUNT(DISTINCT proyecto_id) FILTER (
                           WHERE municipality_id IS NOT NULL
                       ) AS ubicables,
                       -- Lo que suman las chinchetas del mapa. Va al lado de
                       -- «ubicables» a propósito: son dos números distintos y
                       -- sin el segundo, contar las gotas nunca daba el primero.
                       COUNT(DISTINCT (proyecto_id, municipality_id)) FILTER (
                           WHERE municipality_id IS NOT NULL
                       ) AS ubicaciones,
                       COUNT(DISTINCT municipality_id) AS municipios_con_datos,
                       COALESCE((
                           SELECT MAX(conteo)
                           FROM (
                               SELECT COUNT(DISTINCT proyecto_id) AS conteo
                               FROM proyectos_filtrados
                               WHERE municipality_id IS NOT NULL
                               GROUP BY municipality_id
                           ) por_municipio
                       ), 0) AS maximo_por_municipio
                FROM proyectos_filtrados
                """;

        return jdbcTemplate.queryForObject(consulta, (fila, numero) ->
                new ProyeccionTerritorial.Cobertura(
                        fila.getLong("proyectos_visibles"),
                        fila.getLong("ubicables"),
                        fila.getLong("ubicaciones"),
                        fila.getLong("municipios_con_datos"),
                        fila.getLong("maximo_por_municipio")), argumentos.toArray());
    }

    /**
     * Recuento por departamento para la capa departamental.
     *
     * <p>Devuelve el <strong>código DANE</strong> y no solo el identificador
     * interno: es la clave con la que el cliente une estos recuentos con la
     * geometría, que viaja aparte como archivo estático. Unir por nombre sería
     * frágil —«Archipiélago de San Andrés, Providencia y Santa Catalina» se
     * escribe de media docena de formas— y el código no admite ambigüedad.
     *
     * <p>Sale <strong>todo</strong> departamento con proyectos visibles, sin
     * paginar: son ocho. Paginar una lista de ocho elementos que además hay que
     * pintar entera obligaría al cliente a encadenar peticiones para dibujar un
     * solo mapa.
     */
    /**
     * El catálogo entero de departamentos, sin mirar proyectos.
     *
     * <p>No lleva alcance ni filtro <strong>a propósito</strong>: los límites
     * de un departamento no son un dato de un proyecto, son territorio
     * público. Colarle aquí la visibilidad haría que el mapa se despintara
     * solo por cambiar de filtro, y un contorno que aparece y desaparece se
     * lee como un fallo de carga.
     */
    public List<ProyeccionTerritorial.DepartamentoDelCatalogo> catalogoDeDepartamentos() {
        return jdbcTemplate.query("""
                SELECT id, name, dane_code
                FROM departments
                ORDER BY name
                """, (fila, numero) ->
                new ProyeccionTerritorial.DepartamentoDelCatalogo(
                        fila.getObject("id", Long.class),
                        fila.getString("name"),
                        fila.getString("dane_code")));
    }

    public List<ProyeccionTerritorial.DepartamentoAgregado> departamentos(
            AlcanceTerritorial alcance, FiltroTerritorial filtro) {

        List<Object> argumentos = new ArrayList<>();
        String consulta = """
                SELECT ubicacion.department_id AS departamento_id,
                       ubicacion.department_name AS departamento,
                       ubicacion.department_dane_code AS departamento_dane,
                """ + ConsultaTerritorialSql.PRESENCIAS + """
                 AS proyectos
                FROM territorial_project_read proyecto
                JOIN territorial_project_location_read ubicacion
                  ON ubicacion.project_id = proyecto.id
                WHERE ubicacion.department_id IS NOT NULL AND
                """ + ConsultaTerritorialSql.visibilidad(alcance, argumentos)
                + ConsultaTerritorialSql.filtrosPorUbicacion(filtro, argumentos) + """
                GROUP BY ubicacion.department_id, ubicacion.department_name,
                         ubicacion.department_dane_code
                ORDER BY ubicacion.department_name
                """;

        return jdbcTemplate.query(consulta, (fila, numero) ->
                new ProyeccionTerritorial.DepartamentoAgregado(
                        fila.getObject("departamento_id", Long.class),
                        fila.getString("departamento"),
                        fila.getString("departamento_dane"),
                        fila.getLong("proyectos")), argumentos.toArray());
    }

    /**
     * Recuento por hexágono para el mapa de calor.
     *
     * <p>Agrupa por la columna de la resolución pedida —la elige
     * {@code ResolucionHexagonal.paraZoom}, no el cliente— y lo hace
     * <strong>después</strong> de aplicar la visibilidad, nunca antes: un
     * recuento calculado sobre proyectos no publicados revelaría por agregación
     * lo que la ficha esconde, que es una fuga más silenciosa que devolver el
     * proyecto entero.
     *
     * <p>El nombre de la columna se resuelve contra un enum cerrado y jamás se
     * concatena texto recibido del cliente.
     */
    public List<ProyeccionTerritorial.HexagonoAgregado> hexagonos(
            AlcanceTerritorial alcance,
            FiltroTerritorial filtro,
            com.ideario.banco.territorial.domain.ResolucionHexagonal resolucion,
            int limite) {

        List<Object> argumentos = new ArrayList<>();
        String columna = switch (resolucion) {
            case REGIONAL -> "hex_regional";
            case DEPARTAMENTAL -> "hex_departamental";
            case MUNICIPAL -> "hex_municipal";
            case DETALLE -> "hex_detalle";
        };

        String consulta = "SELECT municipio." + columna
                + " AS indice, " + ConsultaTerritorialSql.PRESENCIAS + " AS proyectos, "
                + "AVG(ubicacion.latitude) AS latitud_representativa, "
                + "AVG(ubicacion.longitude) AS longitud_representativa "
                + """
                FROM territorial_project_read proyecto
                JOIN territorial_project_location_read ubicacion
                  ON ubicacion.project_id = proyecto.id
                JOIN municipalities municipio ON municipio.id = ubicacion.municipality_id
                WHERE municipio.""" + columna + " IS NOT NULL AND "
                + ConsultaTerritorialSql.visibilidad(alcance, argumentos)
                + ConsultaTerritorialSql.filtrosPorUbicacion(filtro, argumentos)
                // El espacio es obligatorio: el bloque de texto siguiente empieza
                // en `ORDER`, así que sin él se pega al nombre de la columna y
                // sale `hex_regionalORDER BY`, que no es SQL válido.
                + "GROUP BY municipio." + columna + " "
                // Los espacios van fuera del bloque de texto: Java le quita el
                // blanco del final de cada línea, así que un `ORDER BY ` escrito
                // dentro sale pegado a lo siguiente.
                + "ORDER BY " + ConsultaTerritorialSql.PRESENCIAS + " DESC, indice "
                + """
                LIMIT ?
                """;
        argumentos.add(limite);

        return jdbcTemplate.query(consulta, (fila, numero) ->
                new ProyeccionTerritorial.HexagonoAgregado(
                        fila.getString("indice"),
                        fila.getLong("proyectos"),
                        fila.getDouble("latitud_representativa"),
                        fila.getDouble("longitud_representativa")), argumentos.toArray());
    }

    public List<ProyeccionTerritorial.MunicipioAgregado> municipios(
            AlcanceTerritorial alcance,
            FiltroTerritorial filtro,
            int limite,
            long desplazamiento) {
        List<Object> argumentos = new ArrayList<>();
        String consulta = """
                SELECT ubicacion.municipality_id AS municipio_id,
                       ubicacion.municipality_name AS municipio,
                       ubicacion.municipality_dane_code AS municipio_dane,
                       ubicacion.department_id AS departamento_id,
                       ubicacion.department_name AS departamento,
                       ubicacion.department_dane_code AS departamento_dane,
                       ubicacion.latitude,
                       ubicacion.longitude,
                """ + ConsultaTerritorialSql.PRESENCIAS + """
                 AS proyectos
                FROM territorial_project_read proyecto
                JOIN territorial_project_location_read ubicacion
                  ON ubicacion.project_id = proyecto.id
                WHERE ubicacion.municipality_id IS NOT NULL AND
                """ + ConsultaTerritorialSql.visibilidad(alcance, argumentos)
                + ConsultaTerritorialSql.filtrosPorUbicacion(filtro, argumentos) + """
                GROUP BY ubicacion.municipality_id, ubicacion.municipality_name,
                         ubicacion.municipality_dane_code, ubicacion.department_id,
                         ubicacion.department_name, ubicacion.department_dane_code,
                         ubicacion.latitude, ubicacion.longitude
                ORDER BY ubicacion.department_name, ubicacion.municipality_name,
                         ubicacion.municipality_id
                LIMIT ? OFFSET ?
                """;
        argumentos.add(limite);
        argumentos.add(desplazamiento);

        return jdbcTemplate.query(consulta, (fila, numero) ->
                new ProyeccionTerritorial.MunicipioAgregado(
                        fila.getObject("municipio_id", Long.class),
                        fila.getString("municipio"),
                        fila.getString("municipio_dane"),
                        fila.getObject("departamento_id", Long.class),
                        fila.getString("departamento"),
                        fila.getString("departamento_dane"),
                        fila.getDouble("latitude"),
                        fila.getDouble("longitude"),
                        fila.getLong("proyectos")), argumentos.toArray());
    }

    public List<ProyeccionTerritorial.ProyectoMinimo> proyectos(
            AlcanceTerritorial alcance,
            FiltroTerritorial filtro,
            Short numeroOds,
            int limite,
            long desplazamiento) {
        List<Object> argumentos = new ArrayList<>();
        String consulta = """
                SELECT DISTINCT ON (proyecto.id) proyecto.id,
                       proyecto.code,
                       LEFT(proyecto.title, 160) AS title,
                       proyecto.status,
                       proyecto.owner_id AS autor_id,
                       proyecto.tutor_id AS tutor_id,
                       LEFT(proyecto.summary, 360) AS summary,
                       proyecto.principal_author_name AS autor,
                       proyecto.project_type_name AS tipo,
                       EXTRACT(YEAR FROM COALESCE(
                           proyecto.published_at,
                           proyecto.received_at,
                           proyecto.created_at
                       ))::smallint AS ano,
                       proyecto.category_id AS categoria_id,
                       proyecto.category_name AS categoria,
                       proyecto.category_slug AS categoria_slug,
                       ubicacion.municipality_id AS municipio_id,
                       ubicacion.municipality_name AS municipio,
                       ubicacion.department_name AS departamento,
                       ubicacion.latitude,
                       ubicacion.longitude,
                       documento.id AS documento_id,
                       documento.original_name AS documento_nombre,
                       documento.size AS documento_tamano
                FROM territorial_project_read proyecto
                JOIN territorial_project_location_read ubicacion
                  ON ubicacion.project_id = proyecto.id
                LEFT JOIN LATERAL (
                    SELECT adjunto.id, adjunto.original_name, adjunto.size
                    FROM attachments adjunto
                    WHERE adjunto.project_id = proyecto.id
                      AND adjunto.is_public
                      AND adjunto.deleted_at IS NULL
                    ORDER BY adjunto.id
                    LIMIT 1
                ) documento ON TRUE
                WHERE ubicacion.municipality_id IS NOT NULL AND
                """ + ConsultaTerritorialSql.visibilidad(alcance, argumentos)
                + ConsultaTerritorialSql.filtrosPorUbicacion(filtro, argumentos)
                + ConsultaTerritorialSql.contribucionValidada(numeroOds, argumentos) + """
                ORDER BY proyecto.id, ubicacion.municipality_id
                LIMIT ? OFFSET ?
                """;
        argumentos.add(limite);
        argumentos.add(desplazamiento);

        return jdbcTemplate.query(consulta, (fila, numero) ->
                new ProyeccionTerritorial.ProyectoMinimo(
                        fila.getObject("id", Long.class),
                        fila.getString("code"),
                        fila.getString("title"),
                        fila.getString("status"),
                        fila.getObject("autor_id", Long.class),
                        fila.getObject("tutor_id", Long.class),
                        categoria(fila),
                        new ProyeccionTerritorial.Municipio(
                                fila.getObject("municipio_id", Long.class),
                                fila.getString("municipio"),
                                fila.getDouble("latitude"),
                                fila.getDouble("longitude")),
                        fila.getString("departamento"),
                        fila.getString("summary"),
                        fila.getString("autor"),
                        fila.getString("tipo"),
                        fila.getObject("ano", Short.class),
                        documentoDe(fila),
                        List.of()), argumentos.toArray());
    }

    /**
     * Los ODS validados de un bloque de proyectos, en una sola consulta.
     *
     * <p>Se piden aparte por lo mismo que en el repositorio público: unirlos a
     * la consulta de proyectos multiplicaría cada fila por sus objetivos y
     * habría que volver a plegarla. Y se leen de la misma vista que la cara
     * abierta, que es lo que garantiza que la lista del mapa y la del
     * repositorio digan lo mismo del mismo proyecto.
     */
    public Map<Long, List<ProyeccionTerritorial.OdsEnFila>> odsPorProyecto(List<Long> proyectos) {
        if (proyectos.isEmpty()) {
            return Map.of();
        }
        String marcadores = String.join(",", Collections.nCopies(proyectos.size(), "?"));
        Map<Long, List<ProyeccionTerritorial.OdsEnFila>> porProyecto = new LinkedHashMap<>();
        jdbcTemplate.query("""
                SELECT project_id, sdg_number, sdg_name, sdg_color
                  FROM territorial_validated_sdg_contribution_read
                 WHERE project_id IN (""" + marcadores + """
                )
                 ORDER BY project_id, primary_contribution DESC, sdg_number
                """, fila -> {
            porProyecto.computeIfAbsent(fila.getLong("project_id"), clave -> new ArrayList<>())
                    .add(new ProyeccionTerritorial.OdsEnFila(
                            fila.getShort("sdg_number"),
                            fila.getString("sdg_name"),
                            fila.getString("sdg_color")));
        }, proyectos.toArray());
        return porProyecto;
    }

    public long totalProyectos(
            AlcanceTerritorial alcance, FiltroTerritorial filtro, Short numeroOds) {
        List<Object> argumentos = new ArrayList<>();
        String consulta = """
                SELECT COUNT(DISTINCT proyecto.id)
                FROM territorial_project_read proyecto
                JOIN territorial_project_location_read ubicacion
                  ON ubicacion.project_id = proyecto.id
                WHERE ubicacion.municipality_id IS NOT NULL AND
                """ + ConsultaTerritorialSql.visibilidad(alcance, argumentos)
                + ConsultaTerritorialSql.filtrosPorUbicacion(filtro, argumentos)
                + ConsultaTerritorialSql.contribucionValidada(numeroOds, argumentos);
        Long total = jdbcTemplate.queryForObject(consulta, Long.class, argumentos.toArray());
        return total == null ? 0 : total;
    }

    public Optional<ProyeccionTerritorial.Ficha> porCodigo(
            String codigo, AlcanceTerritorial alcance) {
        List<Object> argumentos = new ArrayList<>();
        argumentos.add(codigo);
        String consulta = """
                SELECT proyecto.id,
                       proyecto.code,
                       proyecto.title,
                       proyecto.status,
                       proyecto.owner_id AS autor_id,
                       proyecto.tutor_id AS tutor_id,
                       proyecto.principal_author_name AS autor,
                       proyecto.group_name AS grupo,
                       proyecto.category_id AS categoria_id,
                       proyecto.category_name AS categoria,
                       proyecto.category_slug AS categoria_slug,
                       proyecto.project_type_name AS tipo,
                       proyecto.created_at,
                       proyecto.received_at AS recibido_el,
                       proyecto.published_at AS publicado_el,
                       proyecto.summary,
                       proyecto.general_objective,
                       proyecto.specific_objectives,
                       proyecto.impact,
                       proyecto.municipality_id AS municipio_id,
                       proyecto.municipality_name AS municipio,
                       proyecto.department_id AS departamento_id,
                       proyecto.department_name AS departamento,
                       proyecto.latitude,
                       proyecto.longitude
                FROM territorial_project_read proyecto
                WHERE proyecto.code = ? AND
                """
                + ConsultaTerritorialSql.visibilidad(alcance, argumentos);

        return jdbcTemplate.query(consulta, (fila, numero) -> ficha(fila), argumentos.toArray())
                .stream().findFirst();
    }

    public List<ProyeccionTerritorial.Opcion> opciones(
            TipoFiltroTerritorial tipo,
            String texto,
            AlcanceTerritorial alcance,
            int limite,
            long desplazamiento) {
        List<Object> argumentos = new ArrayList<>();
        String origen = origenDeOpciones(tipo);
        String consulta = "SELECT opcion_id, opcion_nombre FROM (" + origen + " WHERE "
                + ConsultaTerritorialSql.visibilidad(alcance, argumentos)
                + condicionDeOpcion(tipo)
                + ") opciones WHERE lower(opcion_nombre) LIKE lower(?) ESCAPE '!' "
                + "ORDER BY lower(opcion_nombre), opcion_id LIMIT ? OFFSET ?";
        argumentos.add(ConsultaTerritorialSql.patronLiteral(texto));
        argumentos.add(limite);
        argumentos.add(desplazamiento);
        return jdbcTemplate.query(consulta, (fila, numero) -> new ProyeccionTerritorial.Opcion(
                fila.getString("opcion_id"), fila.getString("opcion_nombre")), argumentos.toArray());
    }

    public long totalOpciones(
            TipoFiltroTerritorial tipo, String texto, AlcanceTerritorial alcance) {
        List<Object> argumentos = new ArrayList<>();
        String consulta = "SELECT COUNT(*) FROM (" + origenDeOpciones(tipo) + " WHERE "
                + ConsultaTerritorialSql.visibilidad(alcance, argumentos)
                + condicionDeOpcion(tipo)
                + ") opciones WHERE lower(opcion_nombre) LIKE lower(?) ESCAPE '!'";
        argumentos.add(ConsultaTerritorialSql.patronLiteral(texto));
        Long total = jdbcTemplate.queryForObject(consulta, Long.class, argumentos.toArray());
        return total == null ? 0 : total;
    }

    private ProyeccionTerritorial.Ficha ficha(ResultSet fila) throws SQLException {
        long proyectoId = fila.getLong("id");
        ProyeccionTerritorial.Ubicacion ubicacion = ubicacion(fila);
        return new ProyeccionTerritorial.Ficha(
                fila.getObject("id", Long.class),
                fila.getString("code"),
                fila.getString("title"),
                fila.getString("status"),
                fila.getObject("autor_id", Long.class),
                fila.getObject("tutor_id", Long.class),
                fila.getString("autor"),
                fila.getString("grupo"),
                categoria(fila),
                fila.getString("tipo"),
                instante(fila.getTimestamp("created_at")),
                instante(fila.getTimestamp("recibido_el")),
                instante(fila.getTimestamp("publicado_el")),
                fila.getString("summary"),
                fila.getString("general_objective"),
                comoLista(fila.getArray("specific_objectives")),
                fila.getString("impact"),
                ubicacion,
                adjuntosPublicos(proyectoId),
                odsValidados(proyectoId));
    }

    private List<ProyeccionTerritorial.Adjunto> adjuntosPublicos(long proyectoId) {
        return jdbcTemplate.query("""
                SELECT adjunto.id, adjunto.original_name, adjunto.size
                FROM territorial_public_attachment_read adjunto
                WHERE adjunto.project_id = ?
                ORDER BY adjunto.id
                """, (fila, numero) -> new ProyeccionTerritorial.Adjunto(
                        fila.getObject("id", Long.class),
                        fila.getString("original_name"),
                        fila.getLong("size")), proyectoId);
    }

    /**
     * El panel territorial solo afirma contribuciones ya respaldadas por un
     * evento completo de validación; la declaración pendiente se ve en la
     * cobertura, no como si fuera un indicador institucional.
     */
    private List<ProyeccionTerritorial.ContribucionOds> odsValidados(long proyectoId) {
        return jdbcTemplate.query("""
                SELECT contribucion.sdg_number,
                       contribucion.sdg_name,
                       contribucion.sdg_color,
                       contribucion.primary_contribution,
                       contribucion.contribution,
                       contribucion.automated
                FROM territorial_validated_sdg_contribution_read contribucion
                WHERE contribucion.project_id = ?
                ORDER BY contribucion.primary_contribution DESC, contribucion.sdg_number
                """, (fila, numero) -> new ProyeccionTerritorial.ContribucionOds(
                        fila.getShort("sdg_number"),
                        fila.getString("sdg_name"),
                        fila.getString("sdg_color"),
                        fila.getBoolean("primary_contribution"),
                        fila.getString("contribution"),
                        fila.getBoolean("automated")), proyectoId);
    }

    private static String origenDeOpciones(TipoFiltroTerritorial tipo) {
        return switch (tipo) {
            case CATEGORIA -> """
                    SELECT DISTINCT proyecto.category_id::text AS opcion_id,
                           proyecto.category_name AS opcion_nombre
                    FROM territorial_project_read proyecto
                    """;
            case ESTADO -> """
                    SELECT DISTINCT proyecto.status AS opcion_id,
                           CASE proyecto.status
                               WHEN 'borrador' THEN 'Borrador'
                               WHEN 'enviado' THEN 'Enviado'
                               WHEN 'en_revision' THEN 'En revisión'
                               WHEN 'devuelto' THEN 'Devuelto'
                               WHEN 'aprobado' THEN 'Aprobado'
                               WHEN 'rechazado' THEN 'Rechazado'
                               WHEN 'publicado' THEN 'Publicado'
                               WHEN 'archivado' THEN 'Archivado'
                           END AS opcion_nombre
                    FROM territorial_project_read proyecto
                    """;
            case GRUPO -> """
                    SELECT DISTINCT proyecto.group_id::text AS opcion_id,
                           proyecto.group_name AS opcion_nombre
                    FROM territorial_project_read proyecto
                    """;
            case ANO -> """
                    SELECT DISTINCT proyecto.year::text AS opcion_id,
                           proyecto.year::text AS opcion_nombre
                    FROM territorial_project_read proyecto
                    """;
        };
    }

    private static String condicionDeOpcion(TipoFiltroTerritorial tipo) {
        return switch (tipo) {
            case CATEGORIA -> " AND proyecto.category_id IS NOT NULL";
            case ESTADO -> "";
            case GRUPO -> " AND proyecto.group_id IS NOT NULL";
            case ANO -> " AND proyecto.year IS NOT NULL";
        };
    }

    private static ProyeccionTerritorial.Categoria categoria(ResultSet fila) throws SQLException {
        Long id = fila.getObject("categoria_id", Long.class);
        return id == null ? null : new ProyeccionTerritorial.Categoria(
                id, fila.getString("categoria"), fila.getString("categoria_slug"));
    }

    /** Sin adjunto público la fila no tiene portada, y eso no es un error. */
    private static ProyeccionTerritorial.Adjunto documentoDe(ResultSet fila) throws SQLException {
        Long id = fila.getObject("documento_id", Long.class);
        return id == null ? null : new ProyeccionTerritorial.Adjunto(
                id, fila.getString("documento_nombre"), fila.getLong("documento_tamano"));
    }

    private static ProyeccionTerritorial.Ubicacion ubicacion(ResultSet fila) throws SQLException {
        Long municipioId = fila.getObject("municipio_id", Long.class);
        return municipioId == null ? null : new ProyeccionTerritorial.Ubicacion(
                municipioId,
                fila.getString("municipio"),
                fila.getObject("departamento_id", Long.class),
                fila.getString("departamento"),
                fila.getDouble("latitude"),
                fila.getDouble("longitude"));
    }

    private static List<String> comoLista(Array columna) throws SQLException {
        if (columna == null) {
            return List.of();
        }
        return Arrays.stream((Object[]) columna.getArray())
                .filter(Objects::nonNull)
                .map(Object::toString)
                .map(String::strip)
                .filter(valor -> !valor.isEmpty())
                .toList();
    }

    private static java.time.Instant instante(Timestamp valor) {
        return valor == null ? null : valor.toInstant();
    }
}
