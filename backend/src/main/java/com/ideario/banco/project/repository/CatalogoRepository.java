package com.ideario.banco.project.repository;

import com.ideario.banco.project.domain.ProjectStatus;
import com.ideario.banco.project.service.FiltroDeCatalogo;
import com.ideario.banco.project.service.FiltroDeProyectosPropios;
import com.ideario.banco.project.service.OrigenAcademico;
import com.ideario.banco.shared.search.CampoBuscable;
import com.ideario.banco.shared.search.RelevanciaDeBusqueda;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * El catálogo de proyectos del panel, con los nombres ya cruzados.
 *
 * <p>Consulta escrita a mano y no una especificación sobre la entidad, por el
 * mismo motivo que la bandeja de validación: la tarjeta necesita la categoría, el
 * autor principal y el municipio, que viven en cuatro tablas distintas. Con la
 * entidad habría que resolverlos después, y eso son tantas consultas como
 * proyectos tenga la página.
 */
@Repository
public class CatalogoRepository {

    /**
     * La escalera del buscador, del campo más decisivo al menos.
     *
     * <p>El orden <strong>es</strong> la taxonomía de la plataforma, y por eso
     * está aquí y no dentro de {@link RelevanciaDeBusqueda}: primero lo que
     * identifica al proyecto (su código, su título), después dónde se aplica
     * bajando de lo general a lo concreto, después de qué entidad sale bajando
     * por la jerarquía académica, y al final lo descriptivo.
     *
     * <p>Escribir «Santa Marta» devuelve así los proyectos de Santa Marta antes
     * que aquel cuyo resumen la menciona de pasada. Los dos aparecen —los dos
     * hablan de Santa Marta— pero no valen lo mismo.
     *
     * <p>El municipio va por encima del departamento a propósito: la
     * coincidencia más fina es la más específica, y quien escribe el nombre de
     * una ciudad está pensando en esa ciudad.
     */
    private static final List<CampoBuscable> ESCALERA_DEL_CATALOGO = List.of(
            CampoBuscable.exacta("proyecto.code"),
            CampoBuscable.empiezaPor("proyecto.title"),
            CampoBuscable.empiezaPor("proyecto.code"),
            CampoBuscable.contiene("proyecto.title"),
            CampoBuscable.contiene("municipio.name"),
            CampoBuscable.contiene("departamento.name"),
            CampoBuscable.exacta("entidad.acronym"),
            CampoBuscable.contiene("entidad.name"),
            CampoBuscable.contiene("facultad.name"),
            CampoBuscable.contiene("asignatura.name"),
            CampoBuscable.contiene("grupo.name"),
            CampoBuscable.contiene("categoria.name"),
            CampoBuscable.contiene("principal.author_name"),
            // `keywords` es un `text[]`, no un texto: la palabra clave se guarda
            // suelta, una por elemento. Se juntan con espacios para poder
            // buscarlas como una frase; buscar dentro del array con `ANY` solo
            // encontraría la palabra clave entera y exacta, y quien escribe
            // «agua» espera dar con «calidad del agua».
            CampoBuscable.contiene("array_to_string(proyecto.keywords, ' ')"),
            CampoBuscable.contiene("proyecto.summary"));

    /**
     * Los cruces van por la izquierda a propósito: un proyecto sin categoría, sin
     * ubicación, sin autor declarado o sin grupo académico tiene que seguir
     * apareciendo en el catálogo. Con cruces internos desaparecería justo lo que
     * falta por completar, que es lo que un administrador más necesita encontrar.
     *
     * <p>La cadena académica sube entera hasta la entidad aunque el proyecto solo
     * guarde su grupo. Se resuelve en la consulta y no traduciendo antes la
     * entidad a su lista de grupos, porque esa lista crece con cada semestre: una
     * universidad con veinte asignaturas y cuatro grupos cada una ya son ochenta
     * identificadores viajando en un {@code IN}, y dentro de dos años el triple.
     * Es la diferencia con la zona, donde sí se traduce, porque ahí el proyecto
     * guarda el municipio y la región no está a un cruce de distancia.
     */
    private static final String ORIGEN_COMUN = """
            FROM projects proyecto
            LEFT JOIN categories categoria ON categoria.id = proyecto.category_id
            LEFT JOIN project_types tipo ON tipo.id = proyecto.project_type_id
            LEFT JOIN municipalities municipio ON municipio.id = proyecto.municipality_id
            LEFT JOIN departments departamento ON departamento.id = municipio.department_id
            LEFT JOIN academic_groups grupo ON grupo.id = proyecto.group_id
            LEFT JOIN subjects asignatura ON asignatura.id = grupo.subject_id
            LEFT JOIN faculties facultad ON facultad.id = asignatura.faculty_id
            LEFT JOIN universities entidad ON entidad.id = facultad.university_id
            """;

    private static final String AUTOR_PRINCIPAL = """
            LEFT JOIN project_authors principal
                   ON principal.project_id = proyecto.id AND principal.is_principal
            """;

    private static final String ROL_DEL_AUTOR = """
            LEFT JOIN LATERAL (
                SELECT rol.name
                FROM user_roles asignacion
                JOIN roles rol ON rol.id = asignacion.role_id
                WHERE asignacion.user_id = principal.user_id
                ORDER BY rol.name
                LIMIT 1
            ) rol_autor ON TRUE
            """;

    private static final String PRIMER_ENVIO = """
            LEFT JOIN LATERAL (
                SELECT MIN(historial.created_at) AS primer_envio
                FROM project_status_history historial
                WHERE historial.project_id = proyecto.id
                  AND historial.new_status = 'enviado'
            ) envio ON TRUE
            """;

    private static final String ORIGEN =
            ORIGEN_COMUN + AUTOR_PRINCIPAL + ROL_DEL_AUTOR + PRIMER_ENVIO;

    /**
     * La búsqueda propia conserva la misma escalera del catálogo, incluido el
     * nombre de autor, pero no cruza sus roles: esa identidad no se proyecta y
     * la autorización ya se resolvió por la fila de la cuenta.
     */
    private static final String ORIGEN_DEL_AUTOR =
            ORIGEN_COMUN + AUTOR_PRINCIPAL + PRIMER_ENVIO;

    private final JdbcTemplate jdbcTemplate;

    public CatalogoRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * Una página del catálogo. Sin buscador, de la carga más reciente a la más
     * antigua: quien abre el panel busca lo que acaba de entrar. Con buscador,
     * por relevancia primero y por fecha dentro de cada escalón.
     */
    public List<FilaDeCatalogo> pagina(FiltroDeCatalogo filtro, int limite, long desplazamiento) {
        List<Object> argumentos = new ArrayList<>();
        RelevanciaDeBusqueda relevancia = relevanciaDe(filtro);

        // En variables y no encadenados en la concatenación: las dos llamadas
        // van añadiendo a la misma lista de argumentos, y su orden tiene que ser
        // el de sus interrogantes en la consulta. Dentro de una expresión eso
        // dependería de que nadie reordene los sumandos al retocar el SQL.
        String recorte = condiciones(filtro, relevancia, argumentos);
        String ordenacion = orden(relevancia, argumentos);

        String consulta = """
                SELECT proyecto.id,
                       proyecto.code,
                       proyecto.title,
                       proyecto.status,
                       proyecto.year,
                       proyecto.created_at,
                       categoria.name AS categoria,
                       proyecto.project_type_id AS tipo_id,
                       tipo.name AS tipo,
                       departamento.name AS departamento,
                       municipio.name AS municipio,
                       principal.user_id AS autor_id,
                       principal.author_name AS autor_nombre,
                       rol_autor.name AS autor_rol,
                       COALESCE(envio.primer_envio, proyecto.created_at) AS recibido_el
                """ + ORIGEN + recorte + ordenacion + " LIMIT ? OFFSET ?";
        argumentos.add(limite);
        argumentos.add(desplazamiento);

        return jdbcTemplate.query(consulta, (fila, numero) -> new FilaDeCatalogo(
                fila.getLong("id"),
                fila.getString("code"),
                fila.getString("title"),
                fila.getString("status"),
                // Con `Short` explícito y no un molde: el driver devuelve un
                // Integer para un SMALLINT, y castearlo a Short revienta en
                // cuanto el proyecto tiene año. Se ve solo con datos reales,
                // porque una columna nula pasa el molde sin quejarse.
                fila.getObject("year", Short.class),
                fila.getString("categoria"),
                (Long) fila.getObject("tipo_id"),
                fila.getString("tipo"),
                fila.getString("departamento"),
                fila.getString("municipio"),
                (Long) fila.getObject("autor_id"),
                fila.getString("autor_nombre"),
                fila.getString("autor_rol"),
                instante(fila.getTimestamp("created_at")),
                instante(fila.getTimestamp("recibido_el"))), argumentos.toArray());
    }

    /**
     * Página privada del autor. La propiedad forma parte incondicional del SQL;
     * no depende de un filtro opcional que pueda olvidarse al llamar.
     */
    public List<FilaDeProyectoPropio> paginaDelAutor(
            FiltroDeProyectosPropios filtro, int limite, long desplazamiento) {

        List<Object> argumentos = new ArrayList<>();
        RelevanciaDeBusqueda relevancia = relevanciaDe(filtro.filtro());
        String recorte = condicionesDelAutor(filtro, relevancia, argumentos);
        String ordenacion = orden(relevancia, argumentos);

        String consulta = """
                SELECT proyecto.id,
                       proyecto.code,
                       proyecto.title,
                       proyecto.status,
                       proyecto.draft_step,
                       proyecto.year,
                       proyecto.created_at,
                       proyecto.updated_at,
                       categoria.name AS categoria,
                       departamento.name AS departamento,
                       municipio.name AS municipio,
                       envio.primer_envio AS recibido_el
                """ + ORIGEN_DEL_AUTOR + recorte + ordenacion + " LIMIT ? OFFSET ?";
        argumentos.add(limite);
        argumentos.add(desplazamiento);

        return jdbcTemplate.query(consulta, (fila, numero) -> new FilaDeProyectoPropio(
                fila.getLong("id"),
                fila.getString("code"),
                fila.getString("title"),
                fila.getString("status"),
                fila.getString("draft_step"),
                fila.getObject("year", Short.class),
                fila.getString("categoria"),
                fila.getString("departamento"),
                fila.getString("municipio"),
                instante(fila.getTimestamp("created_at")),
                instante(fila.getTimestamp("updated_at")),
                instante(fila.getTimestamp("recibido_el"))), argumentos.toArray());
    }

    /** Total con el mismo recorte, para que la paginación sepa cuántas páginas hay. */
    public long total(FiltroDeCatalogo filtro) {
        List<Object> argumentos = new ArrayList<>();
        // El contador no ordena, así que no paga la expresión del ranking: son
        // quince comparaciones por fila que no cambiarían el número.
        String consulta = "SELECT COUNT(*) " + ORIGEN
                + condiciones(filtro, relevanciaDe(filtro), argumentos);
        Long total = jdbcTemplate.queryForObject(consulta, Long.class, argumentos.toArray());
        return total == null ? 0L : total;
    }

    /** Total privado con exactamente el mismo dueño, bandeja y filtros de la página. */
    public long totalDelAutor(FiltroDeProyectosPropios filtro) {
        List<Object> argumentos = new ArrayList<>();
        String consulta = "SELECT COUNT(*) " + ORIGEN_DEL_AUTOR
                + condicionesDelAutor(filtro, relevanciaDe(filtro.filtro()), argumentos);
        Long total = jdbcTemplate.queryForObject(consulta, Long.class, argumentos.toArray());
        return total == null ? 0L : total;
    }

    /**
     * Proyectos de estudiantes asignados a un profesor tutor.
     *
     * <p>La restricción {@code proyecto.tutor_id = ? AND proyecto.owner_id <> ?}
     * es incondicional en el SQL: un profesor nunca puede consultar proyectos de
     * estudiantes ajenos ni colar los suyos propios en esta lista.
     */
    public List<FilaDeCatalogo> paginaDeTutorados(
            Long tutorId, FiltroDeCatalogo filtro, int limite, long desplazamiento) {
        List<Object> argumentos = new ArrayList<>();
        RelevanciaDeBusqueda relevancia = relevanciaDe(filtro);
        String recorte = condicionesDeTutorados(tutorId, filtro, relevancia, argumentos);
        String ordenacion = orden(relevancia, argumentos);

        String consulta = """
                SELECT proyecto.id,
                       proyecto.code,
                       proyecto.title,
                       proyecto.status,
                       proyecto.year,
                       proyecto.created_at,
                       categoria.name AS categoria,
                       proyecto.project_type_id AS tipo_id,
                       tipo.name AS tipo,
                       departamento.name AS departamento,
                       municipio.name AS municipio,
                       principal.user_id AS autor_id,
                       principal.author_name AS autor_nombre,
                       rol_autor.name AS autor_rol,
                       COALESCE(envio.primer_envio, proyecto.created_at) AS recibido_el
                """ + ORIGEN + recorte + ordenacion + " LIMIT ? OFFSET ?";
        argumentos.add(limite);
        argumentos.add(desplazamiento);

        return jdbcTemplate.query(consulta, (fila, numero) -> new FilaDeCatalogo(
                fila.getLong("id"),
                fila.getString("code"),
                fila.getString("title"),
                fila.getString("status"),
                fila.getObject("year", Short.class),
                fila.getString("categoria"),
                (Long) fila.getObject("tipo_id"),
                fila.getString("tipo"),
                fila.getString("departamento"),
                fila.getString("municipio"),
                (Long) fila.getObject("autor_id"),
                fila.getString("autor_nombre"),
                fila.getString("autor_rol"),
                instante(fila.getTimestamp("created_at")),
                instante(fila.getTimestamp("recibido_el"))), argumentos.toArray());
    }

    /** Total de proyectos de estudiantes asignados a un profesor tutor. */
    public long totalDeTutorados(Long tutorId, FiltroDeCatalogo filtro) {
        List<Object> argumentos = new ArrayList<>();
        String consulta = "SELECT COUNT(*) " + ORIGEN
                + condicionesDeTutorados(tutorId, filtro, relevanciaDe(filtro), argumentos);
        Long total = jdbcTemplate.queryForObject(consulta, Long.class, argumentos.toArray());
        return total == null ? 0L : total;
    }

    private static RelevanciaDeBusqueda relevanciaDe(FiltroDeCatalogo filtro) {
        return RelevanciaDeBusqueda.de(filtro.texto(), ESCALERA_DEL_CATALOGO);
    }

    /**
     * Las condiciones se arman una sola vez y las usan la página y el total: si
     * cada una tuviera las suyas, el contador acabaría contando otra cosa que la
     * lista, y nadie se daría cuenta hasta ver una página vacía al final.
     */
    private static String condiciones(
            FiltroDeCatalogo filtro, RelevanciaDeBusqueda relevancia, List<Object> argumentos) {
        StringBuilder donde = new StringBuilder(" WHERE 1 = 1");
        anadirEstados(filtro.estados(), donde, argumentos);
        anadirCondicionesComunes(filtro, relevancia, donde, argumentos);
        return donde.toString();
    }

    private static String condicionesDeTutorados(
            Long tutorId, FiltroDeCatalogo filtro,
            RelevanciaDeBusqueda relevancia, List<Object> argumentos) {
        StringBuilder donde = new StringBuilder(
                " WHERE proyecto.tutor_id = ? AND proyecto.owner_id <> ?");
        argumentos.add(tutorId);
        argumentos.add(tutorId);
        anadirEstados(filtro.estados(), donde, argumentos);
        anadirCondicionesComunes(filtro, relevancia, donde, argumentos);
        return donde.toString();
    }

    /**
     * El dueño se escribe antes que cualquier recorte y nunca es opcional. Una
     * intersección vacía de estados significa «ninguna fila»; no se reutiliza el
     * significado del catálogo administrativo, donde vacío es «sin filtro».
     */
    private static String condicionesDelAutor(
            FiltroDeProyectosPropios filtro,
            RelevanciaDeBusqueda relevancia,
            List<Object> argumentos) {

        StringBuilder donde = new StringBuilder(" WHERE proyecto.owner_id = ?");
        argumentos.add(filtro.autorId());

        Set<ProjectStatus> estados = filtro.estadosEfectivos();
        if (estados.isEmpty()) {
            donde.append(" AND 1 = 0");
        } else {
            anadirEstados(estados, donde, argumentos);
        }
        anadirCondicionesComunes(filtro.filtro(), relevancia, donde, argumentos);
        return donde.toString();
    }

    private static void anadirEstados(
            Collection<ProjectStatus> estados, StringBuilder donde, List<Object> argumentos) {
        if (estados.isEmpty()) {
            return;
        }
        donde.append(" AND proyecto.status IN (")
                .append(estados.stream().map(e -> "?").collect(Collectors.joining(", ")))
                .append(')');
        estados.forEach(estado -> argumentos.add(estado.valorPersistido()));
    }

    private static void anadirCondicionesComunes(
            FiltroDeCatalogo filtro,
            RelevanciaDeBusqueda relevancia,
            StringBuilder donde,
            List<Object> argumentos) {
        if (filtro.categoriaId() != null) {
            donde.append(" AND proyecto.category_id = ?");
            argumentos.add(filtro.categoriaId());
        }
        if (filtro.ano() != null) {
            donde.append(" AND proyecto.year = ?");
            argumentos.add(filtro.ano());
        }
        if (filtro.cargadoDesde() != null) {
            donde.append(" AND proyecto.created_at >= ?");
            argumentos.add(Timestamp.from(filtro.cargadoDesde()));
        }
        if (filtro.tipoId() != null) {
            donde.append(" AND proyecto.project_type_id = ?");
            argumentos.add(filtro.tipoId());
        }
        // El envío y la publicación no son columnas de `projects`: constan en el
        // historial de estados, que es la única fuente de cuándo ocurrieron. Se
        // usa el PRIMER envío y la ÚLTIMA publicación, que es lo que significan:
        // un proyecto devuelto y reenviado se recibió la primera vez, y uno
        // republicado tras retirarse está publicado desde la última.
        // El « AND » va FUERA del bloque de texto, y no es manía: los bloques de
        // Java eliminan el sangrado incidental, así que un espacio inicial
        // desaparece y la condición se pega a la anterior —«1AND EXISTS»—. Es la
        // misma razón por la que el ORDER BY de más abajo se concatena aparte.
        if (filtro.enviadoDesde() != null) {
            donde.append(" AND ").append("""
                    EXISTS (
                        SELECT 1 FROM project_status_history envio
                        WHERE envio.project_id = proyecto.id
                          AND envio.new_status = 'enviado'
                        HAVING MIN(envio.created_at) >= ?
                    )""");
            argumentos.add(Timestamp.from(filtro.enviadoDesde()));
        }
        if (filtro.publicadoDesde() != null) {
            donde.append(" AND ").append("""
                    EXISTS (
                        SELECT 1 FROM project_status_history publicacion
                        WHERE publicacion.project_id = proyecto.id
                          AND publicacion.new_status = 'publicado'
                        HAVING MAX(publicacion.created_at) >= ?
                    )""");
            argumentos.add(Timestamp.from(filtro.publicadoDesde()));
        }
        // Alguno de los pedidos, no todos: quien filtra por «3 y 4» busca lo que
        // toque salud o educación, no lo que toque las dos cosas. Y solo la
        // declaración vigente —`superseded_at IS NULL`—, porque una versión
        // reemplazada traería proyectos por un ODS que su autor ya retiró.
        if (!filtro.ods().isEmpty()) {
            donde.append(" AND ").append("""
                    EXISTS (
                        SELECT 1
                        FROM project_sdg_declarations declaracion
                        JOIN project_sdg_contributions contribucion
                          ON contribucion.declaration_id = declaracion.id
                        WHERE declaracion.project_id = proyecto.id
                          AND declaracion.superseded_at IS NULL
                          AND contribucion.sdg_number IN (""")
                    .append(filtro.ods().stream()
                            .map(numero -> "?").collect(Collectors.joining(", ")))
                    .append("))");
            argumentos.addAll(filtro.ods());
        }
        // Una región todavía cerrada no abarca ningún municipio, y entonces el
        // catálogo sale vacío. No es lo mismo que no filtrar por zona: si los dos
        // casos cayeran aquí igual, elegir una región cerrada enseñaría todo.
        filtro.municipios().ifPresent(municipios -> {
            if (municipios.isEmpty()) {
                donde.append(" AND 1 = 0");
                return;
            }
            donde.append(" AND proyecto.municipality_id IN (")
                    .append(municipios.stream().map(id -> "?").collect(Collectors.joining(", ")))
                    .append(')');
            argumentos.addAll(municipios);
        });
        anadirOrigen(filtro.origen(), donde, argumentos);
        if (!relevancia.vacia()) {
            donde.append(" AND ").append(relevancia.condicion());
            argumentos.addAll(relevancia.argumentos());
        }
    }

    /**
     * Los cuatro niveles se aplican sumados y no «el más fino manda». El cliente
     * manda uno solo, así que en la práctica es una condición; y si llegaran dos
     * que no encajan entre sí —una facultad de otra entidad— el resultado es
     * vacío, que es la respuesta correcta a una pregunta imposible.
     *
     * <p>Se filtra por el identificador del nivel y no por el del grupo del
     * proyecto: así un proyecto sin grupo declarado desaparece de cualquier
     * recorte académico, que es lo que corresponde, pero sigue apareciendo
     * cuando no se recorta por origen.
     */
    private static void anadirOrigen(
            OrigenAcademico origen, StringBuilder donde, List<Object> argumentos) {
        if (origen.vacio()) {
            return;
        }
        if (origen.entidadId() != null) {
            donde.append(" AND entidad.id = ?");
            argumentos.add(origen.entidadId());
        }
        if (origen.facultadId() != null) {
            donde.append(" AND facultad.id = ?");
            argumentos.add(origen.facultadId());
        }
        if (origen.asignaturaId() != null) {
            donde.append(" AND asignatura.id = ?");
            argumentos.add(origen.asignaturaId());
        }
        if (origen.grupoId() != null) {
            donde.append(" AND proyecto.group_id = ?");
            argumentos.add(origen.grupoId());
        }
    }

    /**
     * La fecha sigue desempatando dentro de cada escalón de relevancia, y sigue
     * siendo el único criterio cuando no hay búsqueda. Sin ese desempate, dos
     * proyectos que casan por el mismo campo salen en el orden que quiera el
     * planificador, y ese orden puede cambiar entre dos páginas de la misma
     * consulta: aparecería el mismo proyecto dos veces y otro ninguna.
     */
    private static String orden(RelevanciaDeBusqueda relevancia, List<Object> argumentos) {
        if (relevancia.vacia()) {
            return " ORDER BY proyecto.created_at DESC, proyecto.id DESC";
        }
        argumentos.addAll(relevancia.argumentos());
        return " ORDER BY " + relevancia.expresionDeOrden()
                + ", proyecto.created_at DESC, proyecto.id DESC";
    }

    private static Instant instante(Timestamp marca) {
        return marca == null ? null : marca.toInstant();
    }
}
