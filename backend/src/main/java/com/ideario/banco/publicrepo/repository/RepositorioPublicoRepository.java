package com.ideario.banco.publicrepo.repository;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Lecturas del repositorio público.
 *
 * <p>La condición de visibilidad vive en {@link #VISIBLE} y se aplica
 * <strong>en la consulta</strong>, nunca filtrando en memoria: traer filas no
 * publicables y descartarlas después convierte cualquier despiste posterior en
 * una fuga.
 *
 * <p>Son las dos condiciones de RN-006 juntas, estado y consentimiento. Un
 * proyecto cuyo consentimiento se retirara dejaría de aparecer al instante,
 * porque la consulta lo comprueba cada vez.
 */
@Repository
public class RepositorioPublicoRepository {

    private static final String VISIBLE = """
            WHERE proyecto.status = 'publicado'
              AND EXISTS (
                  SELECT 1 FROM publication_consents consentimiento
                  WHERE consentimiento.project_id = proyecto.id AND consentimiento.accepted
              )
            """;

    private static final String ORIGEN = """
            FROM projects proyecto
            LEFT JOIN categories categoria ON categoria.id = proyecto.category_id
            LEFT JOIN project_types tipo ON tipo.id = proyecto.project_type_id
            LEFT JOIN municipalities municipio ON municipio.id = proyecto.municipality_id
            LEFT JOIN departments departamento ON departamento.id = municipio.department_id
            LEFT JOIN academic_groups grupo ON grupo.id = proyecto.group_id
            LEFT JOIN subjects asignatura ON asignatura.id = grupo.subject_id
            LEFT JOIN faculties facultad ON facultad.id = asignatura.faculty_id
            LEFT JOIN universities universidad ON universidad.id = facultad.university_id
            LEFT JOIN project_authors principal
                   ON principal.project_id = proyecto.id AND principal.is_principal
            LEFT JOIN users tutor ON tutor.id = proyecto.tutor_id
            LEFT JOIN LATERAL (
                SELECT rol.name
                FROM user_roles asignacion
                JOIN roles rol ON rol.id = asignacion.role_id
                WHERE asignacion.user_id = principal.user_id
                ORDER BY rol.name
                LIMIT 1
            ) rol_autor ON TRUE
            LEFT JOIN LATERAL (
                SELECT MAX(historial.created_at) AS publicado_el
                FROM project_status_history historial
                WHERE historial.project_id = proyecto.id AND historial.new_status = 'publicado'
            ) publicacion ON TRUE
            LEFT JOIN LATERAL (
                SELECT adjunto.id, adjunto.original_name, adjunto.size
                FROM attachments adjunto
                WHERE adjunto.project_id = proyecto.id
                  AND adjunto.is_public
                  AND adjunto.deleted_at IS NULL
                ORDER BY adjunto.id
                LIMIT 1
            ) documento_principal ON TRUE
            """;

    private final JdbcTemplate jdbcTemplate;

    public RepositorioPublicoRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<ProyeccionPublica.Fila> listar(
            FiltroPublico filtro, OrdenPublico orden, int limite, long desplazamiento) {

        List<Object> argumentos = new ArrayList<>();
        String consulta = """
                SELECT proyecto.code,
                       proyecto.title,
                       proyecto.summary,
                       categoria.name AS categoria,
                       tipo.name AS tipo,
                       departamento.name AS departamento,
                       municipio.name AS municipio,
                       principal.author_name AS autor,
                       rol_autor.name AS tipo_autor,
                       proyecto.year,
                       publicacion.publicado_el,
                       documento_principal.id AS documento_id,
                       documento_principal.original_name AS documento_nombre,
                       documento_principal.size AS documento_tamano,
                       proyecto.community_name,
                       proyecto.beneficiaries_count,
                       proyecto.academic_period
                """ + ORIGEN + VISIBLE + condiciones(filtro, argumentos)
                // La cláusula sale del enum, jamás del cliente.
                + " ORDER BY " + orden.clausulaSql() + " LIMIT ? OFFSET ?";
        argumentos.add(limite);
        argumentos.add(desplazamiento);

        return jdbcTemplate.query(consulta, (fila, numero) -> new ProyeccionPublica.Fila(
                fila.getString("code"),
                fila.getString("title"),
                fila.getString("summary"),
                fila.getString("categoria"),
                fila.getString("tipo"),
                fila.getString("departamento"),
                fila.getString("municipio"),
                fila.getString("autor"),
                tipoDeAutor(fila.getString("tipo_autor")),
                comoCorto(fila.getObject("year")),
                instante(fila.getTimestamp("publicado_el")),
                adjuntoPrincipal(fila),
                java.util.List.of(),
                fila.getString("community_name"),
                comoEntero(fila.getObject("beneficiaries_count")),
                fila.getString("academic_period")), argumentos.toArray());
    }

    /**
     * Contribución ODS validada de varios proyectos, en una sola consulta.
     *
     * <p>Va aparte del listado y no unida a él porque unirla multiplicaría cada
     * proyecto por sus objetivos y obligaría a plegar el resultado en memoria.
     * Y va en bloque y no por proyecto porque lo segundo son tantas consultas
     * como filas tenga la página, que es el N+1 que `AGENTS.md` §8 prohíbe.
     *
     * <p>Lee de `territorial_validated_sdg_contribution_read`, que ya impone la
     * validación: aquí no se decide qué cuenta como validado.
     */
    public java.util.Map<String, java.util.List<ProyeccionPublica.Ods>> odsPorCodigo(
            java.util.Collection<String> codigos) {
        if (codigos == null || codigos.isEmpty()) {
            return java.util.Map.of();
        }

        String marcadores = String.join(",", java.util.Collections.nCopies(codigos.size(), "?"));
        String consulta = """
                SELECT proyecto.code AS codigo,
                       ods.sdg_number AS numero,
                       ods.sdg_name AS nombre,
                       ods.sdg_color AS color
                  FROM territorial_validated_sdg_contribution_read ods
                  JOIN projects proyecto ON proyecto.id = ods.project_id
                 WHERE proyecto.code IN (""" + marcadores + """
                )
                 ORDER BY proyecto.code, ods.sdg_number
                """;

        java.util.Map<String, java.util.List<ProyeccionPublica.Ods>> porCodigo =
                new java.util.LinkedHashMap<>();
        jdbcTemplate.query(consulta, fila -> {
            porCodigo.computeIfAbsent(fila.getString("codigo"), clave -> new java.util.ArrayList<>())
                    .add(new ProyeccionPublica.Ods(
                            fila.getInt("numero"),
                            fila.getString("nombre"),
                            fila.getString("color")));
        }, codigos.toArray());
        return porCodigo;
    }

    public long total(FiltroPublico filtro) {
        List<Object> argumentos = new ArrayList<>();
        String consulta = "SELECT COUNT(*) " + ORIGEN + VISIBLE + condiciones(filtro, argumentos);
        Long total = jdbcTemplate.queryForObject(consulta, Long.class, argumentos.toArray());
        return total == null ? 0L : total;
    }

    /** El código es la clave pública: expone menos que el identificador interno. */
    public Optional<ProyeccionPublica.Ficha> porCodigo(String codigo) {
        String consulta = """
                SELECT proyecto.id,
                       proyecto.code,
                       proyecto.title,
                       proyecto.summary,
                       proyecto.problem_statement,
                       proyecto.justification,
                       proyecto.general_objective,
                       proyecto.specific_objectives,
                       proyecto.methodology,
                       proyecto.impact,
                       proyecto.keywords,
                       categoria.name AS categoria,
                       tipo.name AS tipo,
                       departamento.name AS departamento,
                       municipio.name AS municipio,
                       universidad.name AS universidad,
                       facultad.name AS facultad,
                       principal.author_name AS autor,
                       rol_autor.name AS tipo_autor,
                       proyecto.year,
                       publicacion.publicado_el,
                       proyecto.community_name,
                       proyecto.community_ally,
                       proyecto.beneficiaries_count,
                       proyecto.academic_period,
                       proyecto.coauthors,
                       tutor.full_name AS tutor_nombre
                """ + ORIGEN + VISIBLE + " AND proyecto.code = ?";

        return jdbcTemplate.query(consulta, (fila, numero) -> new ProyeccionPublica.Ficha(
                fila.getString("code"),
                fila.getString("title"),
                fila.getString("summary"),
                fila.getString("problem_statement"),
                fila.getString("justification"),
                fila.getString("general_objective"),
                comoLista(fila.getArray("specific_objectives")),
                fila.getString("methodology"),
                fila.getString("impact"),
                comoLista(fila.getArray("keywords")),
                fila.getString("categoria"),
                fila.getString("tipo"),
                fila.getString("departamento"),
                fila.getString("municipio"),
                fila.getString("universidad"),
                fila.getString("facultad"),
                fila.getString("autor"),
                tipoDeAutor(fila.getString("tipo_autor")),
                comoCorto(fila.getObject("year")),
                instante(fila.getTimestamp("publicado_el")),
                adjuntosDe(fila.getLong("id")),
                List.of(),
                fila.getString("community_name"),
                fila.getString("community_ally"),
                comoEntero(fila.getObject("beneficiaries_count")),
                fila.getString("academic_period"),
                fila.getString("coauthors"),
                fila.getString("tutor_nombre")), codigo).stream().findFirst();
    }

    /**
     * Títulos públicos con palabras en común, ya ordenados por Jaccard.
     *
     * <p>La misma condición {@link #VISIBLE} excluye lo privado dentro de la
     * consulta. La preselección usa el índice GIN de V31 sobre palabras
     * normalizadas y el porcentaje se calcula antes del {@code LIMIT}: recortar
     * alfabéticamente primero podría dejar fuera precisamente el título más
     * parecido.
     */
    public List<ProyeccionPublica.Candidato> candidatosPublicados(
            long proyectoExcluidoId, String titulo, int porcentajeMinimo, int limite) {
        if (titulo == null || titulo.isBlank()) {
            return List.of();
        }
        if (limite < 1) {
            throw new IllegalArgumentException("El límite de candidatos debe ser positivo");
        }
        if (porcentajeMinimo < 1 || porcentajeMinimo > 100) {
            throw new IllegalArgumentException(
                    "El porcentaje mínimo debe estar entre 1 y 100");
        }

        String consulta = """
                WITH referencia AS (
                    SELECT ideario_palabras_distintas(?::TEXT) AS palabras
                ), puntuados AS (
                    SELECT proyecto.code,
                           proyecto.title,
                           ideario_palabras_distintas(proyecto.title) AS palabras,
                           referencia.palabras AS palabras_referencia,
                           coincidencia.comunes
                      FROM projects proyecto
                      CROSS JOIN referencia
                      CROSS JOIN LATERAL (
                          SELECT COUNT(*)::INTEGER AS comunes
                          FROM unnest(ideario_palabras_distintas(proyecto.title)) AS palabra
                          WHERE palabra = ANY (referencia.palabras)
                      ) coincidencia
                """ + VISIBLE + """
                      AND proyecto.id <> ?
                      AND ideario_palabras_distintas(proyecto.title) && referencia.palabras
                ), comparables AS (
                    SELECT code,
                           title,
                           ROUND(
                           comunes * 100.0
                           / NULLIF(
                               cardinality(palabras) + cardinality(palabras_referencia) - comunes,
                               0)
                           )::INTEGER AS porcentaje_parecido
                      FROM puntuados
                )
                SELECT code, title, porcentaje_parecido
                  FROM comparables
                 WHERE porcentaje_parecido >= ?
                 ORDER BY porcentaje_parecido DESC, code
                 LIMIT ?
                """;

        return jdbcTemplate.query(
                consulta,
                (fila, numero) -> new ProyeccionPublica.Candidato(
                        fila.getString("code"),
                        fila.getString("title"),
                        fila.getInt("porcentaje_parecido")),
                titulo.strip(), proyectoExcluidoId, porcentajeMinimo, limite);
    }

    /** Solo lo que el autor marcó público y sigue vivo. */
    public List<ProyeccionPublica.Adjunto> adjuntosDe(long proyectoId) {
        return jdbcTemplate.query("""
                SELECT id, original_name, size FROM attachments
                 WHERE project_id = ? AND is_public AND deleted_at IS NULL
                 ORDER BY id
                """,
                (fila, numero) -> new ProyeccionPublica.Adjunto(
                        String.valueOf(fila.getLong("id")),
                        fila.getString("original_name"),
                        fila.getLong("size")),
                proyectoId);
    }

    /**
     * Comprueba que el adjunto es descargable por un anónimo: público, vivo y
     * colgando de un proyecto que sigue siendo visible. Las tres condiciones van
     * en la misma consulta para que no puedan comprobarse a medias.
     */
    public boolean esDescargablePorCualquiera(long adjuntoId) {
        Integer visibles = jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM attachments adjunto
                JOIN projects proyecto ON proyecto.id = adjunto.project_id
                """ + VISIBLE + """
                  AND adjunto.id = ?
                  AND adjunto.is_public
                  AND adjunto.deleted_at IS NULL
                """, Integer.class, adjuntoId);
        return visibles != null && visibles > 0;
    }

    /**
     * Opciones con las que el visitante puede acotar el listado.
     *
     * <p>Solo se ofrecen las que <em>tienen</em> algo publicado detrás: un
     * desplegable con veinte categorías de las que dieciocho no dan resultados
     * hace trabajar al visitante para descubrir que no hay nada.
     */
    public List<ProyeccionPublica.Opcion> opcionesDe(String columna) {
        String campo = switch (columna) {
            case "categoria" -> "categoria.id, categoria.name";
            case "tipo" -> "tipo.id, tipo.name";
            case "ano" -> "proyecto.year, proyecto.year";
            case "departamento" -> "departamento.id, departamento.name";
            case "municipio" -> "municipio.id, municipio.name";
            case "facultad" -> "facultad.id, facultad.name";
            case "universidad" -> "universidad.id, universidad.name";
            default -> throw new IllegalArgumentException("Filtro no admitido: " + columna);
        };
        return jdbcTemplate.query(
                "SELECT DISTINCT " + campo + " AS nombre " + ORIGEN + VISIBLE
                        + " AND " + campo.split(",")[0] + " IS NOT NULL ORDER BY 2",
                (fila, numero) -> new ProyeccionPublica.Opcion(
                        String.valueOf(fila.getLong(1)), fila.getString(2)));
    }

    private static String condiciones(FiltroPublico filtro, List<Object> argumentos) {
        StringBuilder sql = new StringBuilder();
        anadir(sql, argumentos, " AND proyecto.category_id = ?", filtro.categoriaId());
        anadir(sql, argumentos, " AND proyecto.project_type_id = ?", filtro.tipoId());
        anadir(sql, argumentos, " AND proyecto.year = ?", filtro.ano());
        anadir(sql, argumentos, " AND departamento.id = ?", filtro.departamentoId());
        anadir(sql, argumentos, " AND proyecto.municipality_id = ?", filtro.municipioId());
        anadir(sql, argumentos, " AND facultad.id = ?", filtro.facultadId());
        anadir(sql, argumentos, " AND universidad.id = ?", filtro.universidadId());

        if (filtro.texto() != null && !filtro.texto().isBlank()) {
            sql.append(" AND (lower(proyecto.title) LIKE ? OR lower(proyecto.summary) LIKE ?)");
            String patron = "%" + filtro.texto().strip().toLowerCase() + "%";
            argumentos.add(patron);
            argumentos.add(patron);
        }
        return sql.toString();
    }

    private static void anadir(
            StringBuilder sql, List<Object> argumentos, String condicion, Object valor) {
        if (valor != null) {
            sql.append(condicion);
            argumentos.add(valor);
        }
    }

    /** El controlador de PostgreSQL entrega `smallint` como Integer, no como Short. */
    private static Short comoCorto(Object valor) {
        return valor instanceof Number numero ? numero.shortValue() : null;
    }

    private static Integer comoEntero(Object valor) {
        return valor instanceof Number numero ? numero.intValue() : null;
    }

    private static ProyeccionPublica.Adjunto adjuntoPrincipal(java.sql.ResultSet fila)
            throws java.sql.SQLException {
        Long id = fila.getObject("documento_id", Long.class);
        return id == null ? null : new ProyeccionPublica.Adjunto(
                String.valueOf(id),
                fila.getString("documento_nombre"),
                fila.getLong("documento_tamano"));
    }

    /** El rol viaja en minúscula, como el resto del contrato del frontend. */
    private static String tipoDeAutor(String rol) {
        return rol == null ? null : rol.toLowerCase();
    }

    /** Las columnas son `text[]` de PostgreSQL, no texto con saltos de línea. */
    private static List<String> comoLista(java.sql.Array columna) throws java.sql.SQLException {
        if (columna == null) {
            return List.of();
        }
        Object[] valores = (Object[]) columna.getArray();
        return Arrays.stream(valores).filter(java.util.Objects::nonNull)
                .map(Object::toString).map(String::strip)
                .filter(valor -> !valor.isEmpty()).toList();
    }

    private static java.time.Instant instante(Timestamp marca) {
        return marca == null ? null : marca.toInstant();
    }
}
