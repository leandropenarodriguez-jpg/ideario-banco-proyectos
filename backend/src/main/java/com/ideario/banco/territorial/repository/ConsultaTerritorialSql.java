package com.ideario.banco.territorial.repository;

import com.ideario.banco.territorial.domain.AlcanceTerritorial;
import java.util.List;

/** Compone solo fragmentos estáticos; todos los valores siguen parametrizados. */
final class ConsultaTerritorialSql {

    private static final String PUBLICABLE = "proyecto.publication_visible";

    /**
     * Lo que cuenta una chincheta del mapa: <strong>presencias</strong>, no
     * proyectos.
     *
     * <p>Una presencia es un par proyecto-municipio. Un proyecto que se aplica
     * en cuatro municipios del Cesar son cuatro presencias, y aparece en los
     * cuatro sitios porque en los cuatro se hace.
     *
     * <p><strong>Por qué no se cuentan proyectos distintos.</strong> Antes cada
     * nivel hacía {@code COUNT(DISTINCT proyecto.id)} sobre su propia
     * agrupación, así que el mismo proyecto contaba una vez en el departamento
     * y otra vez en cada uno de sus municipios: el Cesar decía 10 al alejar y
     * sus municipios sumaban 16 al acercar. Ninguna de las dos cifras mentía,
     * pero no eran la misma magnitud y el mapa las pintaba igual, así que la
     * cantidad parecía inventarse sola al hacer zoom.
     *
     * <p>Contando presencias, <strong>cada par cae en exactamente un municipio,
     * un hexágono y un departamento</strong>. La suma es la misma en los tres
     * niveles y repartirla más fino no la cambia, que es justo lo que se
     * espera de un mapa al acercarse.
     *
     * <p>Va como par y no como {@code COUNT(*)} porque los filtros unen otras
     * tablas: una fila multiplicada por un {@code JOIN} contaría dos veces la
     * misma presencia.
     */
    static final String PRESENCIAS = "COUNT(DISTINCT (proyecto.id, ubicacion.municipality_id))";

    private ConsultaTerritorialSql() {
    }

    static String visibilidad(AlcanceTerritorial alcance, List<Object> argumentos) {
        if (alcance.tipo() == AlcanceTerritorial.Tipo.PUBLICO) {
            return PUBLICABLE;
        }

        argumentos.add(alcance.actorId());
        argumentos.add(alcance.actorId());
        String propio = """
                (proyecto.owner_id = ?
                 AND EXISTS (
                     SELECT 1 FROM territorial_account_read cuenta
                     WHERE cuenta.user_id = ? AND cuenta.can_authenticate
                 ))
                """;
        if (alcance.tipo() == AlcanceTerritorial.Tipo.AUTOR) {
            return "(" + PUBLICABLE + " OR " + propio + ")";
        }

        if (alcance.tipo() == AlcanceTerritorial.Tipo.PROFESOR) {
            argumentos.add(alcance.actorId());
            argumentos.add(alcance.actorId());
            String tutorado = """
                    (proyecto.tutor_id = ?
                     AND EXISTS (
                         SELECT 1
                         FROM territorial_account_read cuenta_prof
                         WHERE cuenta_prof.user_id = ?
                           AND cuenta_prof.can_authenticate
                           AND cuenta_prof.professor
                     ))
                    """;
            return "(" + PUBLICABLE + " OR " + propio + " OR " + tutorado + ")";
        }

        argumentos.add(alcance.actorId());
        String administradorVigente = """
                EXISTS (
                    SELECT 1
                    FROM territorial_account_read cuenta_admin
                    WHERE cuenta_admin.user_id = ?
                      AND cuenta_admin.can_authenticate
                      AND cuenta_admin.administrator
                )
                """;
        return "(" + PUBLICABLE + " OR " + propio + " OR " + administradorVigente + ")";
    }

    static String filtros(FiltroTerritorial filtro, List<Object> argumentos) {
        StringBuilder sql = filtrosComunes(filtro, argumentos);
        anadir(sql, argumentos, " AND proyecto.department_id = ?", filtro.departamentoId());
        anadir(sql, argumentos, " AND proyecto.municipality_id = ?", filtro.municipioId());
        return sql.append(' ').toString();
    }

    /** Filtros para las lecturas que ya expandieron un proyecto por ubicación. */
    static String filtrosPorUbicacion(FiltroTerritorial filtro, List<Object> argumentos) {
        StringBuilder sql = filtrosComunes(filtro, argumentos);
        anadir(sql, argumentos, " AND ubicacion.department_id = ?", filtro.departamentoId());
        anadir(sql, argumentos, " AND ubicacion.municipality_id = ?", filtro.municipioId());
        return sql.append(' ').toString();
    }

    private static StringBuilder filtrosComunes(
            FiltroTerritorial filtro, List<Object> argumentos) {
        StringBuilder sql = new StringBuilder();
        anadir(sql, argumentos, " AND proyecto.category_id = ?", filtro.categoriaId());
        if (filtro.estado() != null) {
            anadir(sql, argumentos, " AND proyecto.status = ?", filtro.estado().valorPersistido());
        }
        anadir(sql, argumentos, " AND proyecto.group_id = ?", filtro.grupoId());
        anadir(sql, argumentos, " AND proyecto.year = ?", filtro.ano());
        return sql;
    }

    /**
     * Recorte por un objetivo de la Agenda 2030 concreto.
     *
     * <p>Mide sobre la contribución <strong>validada</strong>, que es la misma
     * vara que usan los indicadores. Si la ficha del departamento dice «ODS 4 ·
     * 3 proyectos» y la lista de al lado enseñara además los declarados sin
     * validar, los dos números de la misma pantalla se contradirían y no habría
     * forma de saber cuál mira quien la usa.
     *
     * <p>No vive dentro de {@link FiltroTerritorial} porque no es un filtro
     * general del mapa: el calor, los agregados y los conteos por departamento
     * no lo honran. Un campo del filtro que solo obedecen algunas consultas es
     * una mentira en el tipo, y se descubre tarde.
     */
    static String contribucionValidada(Short numeroOds, List<Object> argumentos) {
        if (numeroOds == null) {
            return "";
        }
        argumentos.add(numeroOds);
        // El « AND » va concatenado FUERA del bloque de texto: Java elimina el
        // sangrado incidental y se comería el espacio inicial, dejando la
        // condición pegada a la anterior. Es la trampa que ya rompió el filtro
        // de ODS del catálogo.
        return " AND " + """
                EXISTS (
                    SELECT 1
                    FROM territorial_validated_sdg_contribution_read contribucion
                    WHERE contribucion.project_id = proyecto.id
                      AND contribucion.sdg_number = ?
                )
                """;
    }

    static String patronLiteral(String texto) {
        if (texto == null || texto.isBlank()) {
            return "%";
        }
        String literal = texto.strip().replace("!", "!!").replace("%", "!%").replace("_", "!_");
        return "%" + literal + "%";
    }

    private static void anadir(
            StringBuilder sql, List<Object> argumentos, String condicion, Object valor) {
        if (valor != null) {
            sql.append(condicion);
            argumentos.add(valor);
        }
    }
}
