package com.ideario.banco.territorial.repository;

import com.ideario.banco.territorial.domain.AgrupacionOds;
import com.ideario.banco.territorial.domain.AlcanceTerritorial;
import java.util.ArrayList;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class IndicadoresOdsRepository {

    private static final String SELECT_VISIBLE = """
            SELECT proyecto.id,
                   ubicacion.municipality_id AS municipio_id,
                   COALESCE(ubicacion.municipality_name, 'Sin municipio') AS municipio_nombre,
                   ubicacion.latitude AS municipio_latitud,
                   ubicacion.longitude AS municipio_longitud,
                   ubicacion.department_id AS departamento_id,
                   COALESCE(ubicacion.department_name, 'Sin departamento') AS departamento_nombre,
                   proyecto.category_id AS categoria_id,
                   COALESCE(proyecto.category_name, 'Sin categoría') AS categoria_nombre,
                   proyecto.university_id AS universidad_id,
                   COALESCE(proyecto.university_name, 'Sin universidad') AS universidad_nombre,
                   proyecto.year
            FROM territorial_project_read proyecto
            LEFT JOIN territorial_project_location_read ubicacion
              ON ubicacion.project_id = proyecto.id
            WHERE
            """;

    private final JdbcTemplate jdbcTemplate;

    public IndicadoresOdsRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public ProyeccionIndicadoresOds.Cobertura cobertura(
            AlcanceTerritorial alcance, FiltroTerritorial filtro) {
        List<Object> argumentos = new ArrayList<>();
        String visibles = proyectosVisibles(alcance, filtro, argumentos);
        String consulta = "WITH proyectos_visibles AS (" + visibles + ") " + """
                SELECT COUNT(DISTINCT visible.id) AS proyectos_visibles,
                       COUNT(DISTINCT visible.id) FILTER (
                           WHERE declaracion.declaration_id IS NULL
                       ) AS sin_declaracion,
                       COUNT(DISTINCT visible.id) FILTER (
                           WHERE declaracion.declaration_id IS NOT NULL
                             AND NOT declaracion.validated
                       ) AS declarado_sin_validar,
                       COUNT(DISTINCT visible.id) FILTER (
                           WHERE declaracion.validated
                       ) AS validado
                FROM proyectos_visibles visible
                LEFT JOIN territorial_sdg_declaration_read declaracion
                  ON declaracion.project_id = visible.id
                """;

        return jdbcTemplate.queryForObject(consulta, (fila, numero) ->
                new ProyeccionIndicadoresOds.Cobertura(
                        fila.getLong("proyectos_visibles"),
                        fila.getLong("sin_declaracion"),
                        fila.getLong("declarado_sin_validar"),
                        fila.getLong("validado")), argumentos.toArray());
    }

    public List<ProyeccionIndicadoresOds.Fila> indicadores(
            AgrupacionOds agrupacion,
            AlcanceTerritorial alcance,
            FiltroTerritorial filtro,
            Short numeroOds,
            int limite,
            long desplazamiento) {
        DimensionSql dimension = DimensionSql.de(agrupacion);
        List<Object> argumentos = new ArrayList<>();
        String visibles = proyectosVisibles(alcance, filtro, argumentos);
        String consulta = """
                WITH proyectos_visibles AS (
                    %s
                ),
                criterio_ods AS (
                    SELECT ?::smallint AS numero_ods
                ),
                grupos AS (
                    SELECT %s,
                           COUNT(DISTINCT contribucion.project_id) AS proyectos_unicos
                    FROM proyectos_visibles visible
                    CROSS JOIN criterio_ods criterio
                    JOIN territorial_validated_sdg_contribution_read contribucion
                      ON contribucion.project_id = visible.id
                     AND (criterio.numero_ods IS NULL
                          OR contribucion.sdg_number = criterio.numero_ods)
                    GROUP BY %s
                ),
                grupos_paginados AS (
                    SELECT * FROM grupos
                    ORDER BY lower(grupo_nombre), grupo_id
                    LIMIT ? OFFSET ?
                ),
                ods_por_grupo AS (
                    SELECT %s,
                           contribucion.sdg_number,
                           contribucion.sdg_name,
                           contribucion.sdg_color,
                           COUNT(DISTINCT visible.id) AS proyectos_ods,
                           COUNT(DISTINCT visible.id) FILTER (
                               WHERE contribucion.primary_contribution
                           ) AS principales,
                           COUNT(DISTINCT visible.id) FILTER (
                               WHERE contribucion.automated
                           ) AS automaticos
                    FROM proyectos_visibles visible
                    CROSS JOIN criterio_ods criterio
                    JOIN territorial_validated_sdg_contribution_read contribucion
                      ON contribucion.project_id = visible.id
                     AND (criterio.numero_ods IS NULL
                          OR contribucion.sdg_number = criterio.numero_ods)
                    GROUP BY %s,
                             contribucion.sdg_number,
                             contribucion.sdg_name,
                             contribucion.sdg_color
                )
                SELECT grupo.grupo_id,
                       grupo.grupo_nombre,
                       grupo.grupo_latitud,
                       grupo.grupo_longitud,
                       grupo.proyectos_unicos,
                       indicador.sdg_number,
                       indicador.sdg_name,
                       indicador.sdg_color,
                       indicador.proyectos_ods,
                       indicador.principales,
                       indicador.automaticos
                FROM grupos_paginados grupo
                LEFT JOIN ods_por_grupo indicador ON indicador.grupo_id = grupo.grupo_id
                ORDER BY lower(grupo.grupo_nombre), grupo.grupo_id, indicador.sdg_number
                """.formatted(
                        visibles,
                        dimension.seleccion(),
                        dimension.agrupacion(),
                        dimension.seleccion(),
                        dimension.agrupacion());
        argumentos.add(numeroOds);
        argumentos.add(limite);
        argumentos.add(desplazamiento);

        return jdbcTemplate.query(consulta, (fila, numero) ->
                new ProyeccionIndicadoresOds.Fila(
                        fila.getString("grupo_id"),
                        fila.getString("grupo_nombre"),
                        decimalNullable(fila.getObject("grupo_latitud")),
                        decimalNullable(fila.getObject("grupo_longitud")),
                        fila.getLong("proyectos_unicos"),
                        fila.getObject("sdg_number", Short.class),
                        fila.getString("sdg_name"),
                        fila.getString("sdg_color"),
                        fila.getLong("proyectos_ods"),
                        fila.getLong("principales"),
                        fila.getLong("automaticos")), argumentos.toArray());
    }

    private static Double decimalNullable(Object valor) {
        return valor == null ? null : ((Number) valor).doubleValue();
    }

    public long totalGrupos(
            AgrupacionOds agrupacion,
            AlcanceTerritorial alcance,
            FiltroTerritorial filtro,
            Short numeroOds) {
        DimensionSql dimension = DimensionSql.de(agrupacion);
        List<Object> argumentos = new ArrayList<>();
        String visibles = proyectosVisibles(alcance, filtro, argumentos);
        String consulta = """
                WITH proyectos_visibles AS (
                    %s
                ), criterio_ods AS (
                    SELECT ?::smallint AS numero_ods
                )
                SELECT COUNT(*)
                FROM (
                    SELECT %s
                    FROM proyectos_visibles visible
                    CROSS JOIN criterio_ods criterio
                    JOIN territorial_validated_sdg_contribution_read contribucion
                      ON contribucion.project_id = visible.id
                     AND (criterio.numero_ods IS NULL
                          OR contribucion.sdg_number = criterio.numero_ods)
                    GROUP BY %s
                ) grupos
                """.formatted(visibles, dimension.seleccion(), dimension.agrupacion());
        argumentos.add(numeroOds);
        Long total = jdbcTemplate.queryForObject(consulta, Long.class, argumentos.toArray());
        return total == null ? 0 : total;
    }

    private static String proyectosVisibles(
            AlcanceTerritorial alcance,
            FiltroTerritorial filtro,
            List<Object> argumentos) {
        return SELECT_VISIBLE + ConsultaTerritorialSql.visibilidad(alcance, argumentos)
                + ConsultaTerritorialSql.filtrosPorUbicacion(filtro, argumentos);
    }

    /** Las cinco dimensiones son SQL estático cerrado, nunca nombres del cliente. */
    private record DimensionSql(String seleccion, String agrupacion) {

        static DimensionSql de(AgrupacionOds agrupacion) {
            return switch (agrupacion) {
                case MUNICIPIO -> new DimensionSql("""
                        COALESCE(visible.municipio_id::text, 'sin-municipio') AS grupo_id,
                        visible.municipio_nombre AS grupo_nombre,
                        visible.municipio_latitud AS grupo_latitud,
                        visible.municipio_longitud AS grupo_longitud
                        """, """
                        visible.municipio_id, visible.municipio_nombre,
                        visible.municipio_latitud, visible.municipio_longitud
                        """);
                case DEPARTAMENTO -> new DimensionSql("""
                        COALESCE(visible.departamento_id::text, 'sin-departamento') AS grupo_id,
                        visible.departamento_nombre AS grupo_nombre,
                        NULL::numeric AS grupo_latitud,
                        NULL::numeric AS grupo_longitud
                        """, "visible.departamento_id, visible.departamento_nombre");
                case CATEGORIA -> new DimensionSql("""
                        COALESCE(visible.categoria_id::text, 'sin-categoria') AS grupo_id,
                        visible.categoria_nombre AS grupo_nombre,
                        NULL::numeric AS grupo_latitud,
                        NULL::numeric AS grupo_longitud
                        """, "visible.categoria_id, visible.categoria_nombre");
                case UNIVERSIDAD -> new DimensionSql("""
                        COALESCE(visible.universidad_id::text, 'sin-universidad') AS grupo_id,
                        visible.universidad_nombre AS grupo_nombre,
                        NULL::numeric AS grupo_latitud,
                        NULL::numeric AS grupo_longitud
                        """, "visible.universidad_id, visible.universidad_nombre");
                case ANO -> new DimensionSql("""
                        COALESCE(visible.year::text, 'sin-ano') AS grupo_id,
                        COALESCE(visible.year::text, 'Sin año') AS grupo_nombre,
                        NULL::numeric AS grupo_latitud,
                        NULL::numeric AS grupo_longitud
                        """, "visible.year");
            };
        }
    }
}
