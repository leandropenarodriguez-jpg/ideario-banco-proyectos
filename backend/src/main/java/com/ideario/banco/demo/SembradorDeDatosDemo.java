package com.ideario.banco.demo;

import com.ideario.banco.ods.service.DatosDemoDeOdsService;
import com.ideario.banco.project.domain.FichaProyecto;
import com.ideario.banco.project.domain.ProjectEntity;
import com.ideario.banco.project.domain.ProjectStatus;
import com.ideario.banco.shared.storage.AlmacenamientoObjetos;
import com.ideario.banco.taxonomy.domain.AcademicGroupEntity;
import com.ideario.banco.taxonomy.domain.FacultyEntity;
import com.ideario.banco.taxonomy.domain.SubjectEntity;
import com.ideario.banco.taxonomy.domain.UniversityEntity;
import com.ideario.banco.user.domain.AccountStatus;
import com.ideario.banco.user.domain.RoleName;
import com.ideario.banco.user.domain.UserEntity;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Carga de datos de demostración. Solo se activa con el perfil `demo`, nunca
 * en producción, y por eso no vive en una migración de Flyway.
 *
 * <p>Escribe con SQL explícito y no con las factorías de dominio por dos
 * razones: los registros deben quedar fechados en el pasado —{@code created_at}
 * lo fija la auditoría de JPA en el momento del guardado, y sin fechas
 * históricas no hay serie de doce meses ni actividad reciente creíble—, y
 * porque ni {@code AttachmentEntity} ni el rol ADMINISTRADOR tienen un camino
 * de creación en el dominio.
 *
 * <p>Aun así, cada proyecto se construye antes en memoria con
 * {@code ProjectEntity} y recorre su ciclo con {@code cambiarEstado}: si una
 * ruta de estados fuera ilegal, el sembrador falla al construirla y no llega a
 * escribir nada. Los datos que produce son, por tanto, alcanzables por la
 * aplicación real.
 */
@Component
@Profile("demo & !prod")
public class SembradorDeDatosDemo implements ApplicationRunner {

    private static final Logger LOGGER = LoggerFactory.getLogger(SembradorDeDatosDemo.class);

    static final String PASSWORD_ADMINISTRADOR = "Adm1n.Ideario2026";
    static final String PASSWORD_AUTORES = "Demo.Ideario2026";

    private static final int PROYECTOS_CON_ADJUNTOS = 20;
    private static final long DIAS_DE_VENTANA = 365;
    /** Margen final para que ninguna transición quede fechada en el futuro. */
    private static final long HORAS_DE_MARGEN = 6;
    private static final long SEMILLA_ALEATORIA = 20260725L;
    /**
     * Separación entre los envíos de la cola pendiente. Con tres días, nueve
     * proyectos se reparten entre 3 y 27 días de espera y cubren los tres tramos
     * de la bandeja: en plazo, fuera de plazo y parado.
     */
    private static final int DIAS_ENTRE_PENDIENTES = 3;

    private final JdbcTemplate jdbcTemplate;
    private final PasswordEncoder passwordEncoder;
    private final AlmacenamientoObjetos almacenamiento;
    private final DatosDemoDeOdsService datosDemoDeOds;
    private final Random aleatorio = new Random(SEMILLA_ALEATORIA);

    public SembradorDeDatosDemo(
            JdbcTemplate jdbcTemplate,
            PasswordEncoder passwordEncoder,
            AlmacenamientoObjetos almacenamiento,
            DatosDemoDeOdsService datosDemoDeOds) {
        this.jdbcTemplate = jdbcTemplate;
        this.passwordEncoder = passwordEncoder;
        this.almacenamiento = almacenamiento;
        this.datosDemoDeOds = datosDemoDeOds;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments argumentos) {
        Map<String, Long> municipiosPorCodigo = catalogo("SELECT dane_code, id FROM municipalities");

        // La taxonomía tiene su propia guarda: una base sembrada antes del
        // bloque 1.C la recibe al volver a arrancar, sin duplicar lo demás.
        if (!taxonomiaSembrada()) {
            sembrarTaxonomia(municipiosPorCodigo);
        }

        if (yaSembrado()) {
            consolidarSoloUniversidadDelMagdalena(municipiosPorCodigo);
            asegurarPropietariosDemo();
            asignarGrupoALosProyectosSinGrupo();
            asignarTutoresALosProyectosDeEstudiantes();
            asegurarCoberturasTerritorialesDemo(municipiosPorCodigo);
            enriquecerProyectosComunitariosDemo();
            asegurarBinariosDeAdjuntosDemo();
            asegurarOdsDeDemostracion();
            reanclarFechasAHoy();
            reanclarLaColaPendiente();
            // También para bases ya sembradas: llegaron después.
            sembrarAnalisisDeDemostracion();
            sembrarNotificacionesDeDemostracion();
            LOGGER.info("Datos de demostración ya presentes; no se vuelve a sembrar.");
            return;
        }

        Instant inicioDeVentana = Instant.now().minus(Duration.ofDays(DIAS_DE_VENTANA));
        Map<String, Long> categoriasPorClave = catalogo("SELECT slug, id FROM categories WHERE slug IS NOT NULL");
        Map<String, Long> tiposPorNombre = catalogo("SELECT name, id FROM project_types");
        Map<RoleName, Long> rolesPorNombre = new HashMap<>();
        jdbcTemplate.query("SELECT name, id FROM roles", fila -> {
            rolesPorNombre.put(RoleName.valueOf(fila.getString("name")), fila.getLong("id"));
        });

        long administradorId = sembrarAdministrador(rolesPorNombre, inicioDeVentana);
        List<Long> autoresId = sembrarAutores(
                rolesPorNombre, municipiosPorCodigo, administradorId, inicioDeVentana);
        sembrarProyectos(
                autoresId, administradorId, categoriasPorClave, tiposPorNombre,
                municipiosPorCodigo, inicioDeVentana);
        asegurarCoberturasTerritorialesDemo(municipiosPorCodigo);
        enriquecerProyectosComunitariosDemo();
        asignarGrupoALosProyectosSinGrupo();
        asignarTutoresALosProyectosDeEstudiantes();
        asegurarOdsDeDemostracion();
        reanclarLaColaPendiente();
        sembrarAnalisisDeDemostracion();
        sembrarNotificacionesDeDemostracion();

        LOGGER.info("Datos de demostración sembrados: 1 administrador, {} autores, {} proyectos "
                        + "y la taxonomía de {} universidades.",
                autoresId.size(), DatosDemo.PROYECTOS.size(),
                DatosDeTaxonomiaDemo.UNIVERSIDADES.size());
    }

    /**
     * Si una base de datos demo ya existía (por ejemplo creada cuando se usaba MinIO)
     * y ahora arranca con almacenamiento en disco local, repone de forma idempotente
     * los PDF de demostración que falten en el directorio local para que la vista
     * previa y la descarga funcionen sin errores.
     */
    private void asegurarBinariosDeAdjuntosDemo() {
        List<Object[]> faltantes = new ArrayList<>();
        jdbcTemplate.query("""
                SELECT adjunto.id,
                       adjunto.stored_name,
                       adjunto.original_name,
                       adjunto.content_type,
                       proyecto.title,
                       proyecto.problem_statement,
                       proyecto.methodology
                  FROM attachments adjunto
                  JOIN projects proyecto ON proyecto.id = adjunto.project_id
                 WHERE adjunto.deleted_at IS NULL
                   AND adjunto.content_type = 'application/pdf'
                """, fila -> {
            String clave = fila.getString("stored_name");
            if (clave != null && !clave.isBlank() && !almacenamiento.existe(clave)) {
                faltantes.add(new Object[] {
                    fila.getLong("id"),
                    clave,
                    fila.getString("original_name"),
                    fila.getString("title"),
                    fila.getString("problem_statement"),
                    fila.getString("methodology")
                });
            }
        });

        for (Object[] registro : faltantes) {
            long adjuntoId = (Long) registro[0];
            String clave = (String) registro[1];
            String nombreOriginal = registro[2] != null ? (String) registro[2] : "documento-principal.pdf";
            String titulo = registro[3] != null ? (String) registro[3] : "Proyecto Ideario Universidad del Magdalena";
            String problema = registro[4] != null ? (String) registro[4] : "Documento de soporte institucional.";
            String metodologia = registro[5] != null ? (String) registro[5] : "Intervención comunitaria aplicada.";

            byte[] contenido = GeneradorDePdf.documento(titulo, List.of(
                    "Documento de respaldo restaurado para " + nombreOriginal + ".",
                    "Planteamiento del problema: " + problema,
                    "Metodología: " + metodologia));
            almacenamiento.guardar(clave, contenido, "application/pdf");
            jdbcTemplate.update(
                    "UPDATE attachments SET size = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
                    (long) contenido.length, adjuntoId);
        }
        if (!faltantes.isEmpty()) {
            LOGGER.info("Restaurados {} archivos PDF demo en el almacenamiento vigente.", faltantes.size());
        }
    }

    /**
     * Completa de forma idempotente los metadatos comunitarios y el periodo
     * académico (V36) en proyectos demo que aún no los tengan definidos, sin
     * sobrescribir valores editados por los usuarios.
     */
    private void enriquecerProyectosComunitariosDemo() {
        jdbcTemplate.update("""
                UPDATE projects proyecto
                   SET community_name = COALESCE(
                           proyecto.community_name,
                           (SELECT COALESCE(loc.populated_center, loc.reservation)
                              FROM project_locations loc
                             WHERE loc.project_id = proyecto.id
                               AND (loc.populated_center IS NOT NULL OR loc.reservation IS NOT NULL)
                             ORDER BY loc.id
                             LIMIT 1),
                           (SELECT 'Comunidad de ' || mun.name
                              FROM municipalities mun
                             WHERE mun.id = proyecto.municipality_id)
                       ),
                       community_ally = COALESCE(
                           proyecto.community_ally,
                           (SELECT 'Junta de Acción Comunal de ' || mun.name
                              FROM municipalities mun
                             WHERE mun.id = proyecto.municipality_id)
                       ),
                       beneficiaries_count = COALESCE(
                           proyecto.beneficiaries_count,
                           80 + ((proyecto.id::int * 37) % 340)
                       ),
                       academic_period = COALESCE(
                           proyecto.academic_period,
                           COALESCE(proyecto.year::text, '2026') || '-I'
                       ),
                       updated_at = CURRENT_TIMESTAMP
                 WHERE proyecto.community_name IS NULL
                    OR proyecto.community_ally IS NULL
                    OR proyecto.beneficiaries_count IS NULL
                    OR proyecto.academic_period IS NULL
                """);
    }

    private boolean yaSembrado() {
        Integer existentes = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM users WHERE lower(email) = lower(?)",
                Integer.class, DatosDemo.CORREO_ADMINISTRADOR);
        return existentes != null && existentes > 0;
    }

    /**
     * Añade cobertura territorial variada a los proyectos publicados, incluso
     * cuando la base fue sembrada antes de que existiera {@code project_locations}.
     *
     * <p>No borra ni sustituye lugares añadidos desde la aplicación. Completa
     * únicamente la pareja proyecto/municipio que falta y aprovecha la fila de
     * compatibilidad creada por V24 cuando ya existe. Por eso se puede ejecutar
     * en cada arranque del perfil demo sin duplicar gotas.
     */
    private void asegurarCoberturasTerritorialesDemo(Map<String, Long> municipios) {
        int proyectosEncontrados = 0;

        for (DatosDemo.CoberturaDemo cobertura : DatosDemo.COBERTURAS_TERRITORIALES) {
            List<Long> proyectos = jdbcTemplate.queryForList(
                    "SELECT id FROM projects WHERE title = ? ORDER BY id LIMIT 1",
                    Long.class, cobertura.tituloDelProyecto());
            if (proyectos.isEmpty()) {
                LOGGER.warn("No se encontró el proyecto demo para repartir su cobertura: {}",
                        cobertura.tituloDelProyecto());
                continue;
            }

            proyectosEncontrados++;
            long proyectoId = proyectos.getFirst();
            for (DatosDemo.LugarDemo lugar : cobertura.lugares()) {
                Long municipioId = municipios.get(lugar.municipio());
                if (municipioId == null) {
                    throw new IllegalStateException(
                            "Municipio demo inexistente: " + lugar.municipio());
                }

                // La coordenada se completa con COALESCE como el resto: si alguien
                // movió el punto desde la aplicación, el sembrador no se lo pisa
                // al siguiente arranque. Las dos columnas van juntas porque la
                // base exige que estén ambas o ninguna.
                jdbcTemplate.update("""
                        UPDATE project_locations
                           SET populated_center = COALESCE(populated_center, ?),
                               reservation = COALESCE(reservation, ?),
                               latitude = COALESCE(latitude, ?),
                               longitude = COALESCE(longitude, ?),
                               is_affected_population = TRUE,
                               is_target_population = TRUE,
                               updated_at = CURRENT_TIMESTAMP
                         WHERE project_id = ? AND municipality_id = ?
                           AND (populated_center IS NULL
                                OR (CAST(? AS VARCHAR) IS NOT NULL AND reservation IS NULL)
                                OR (CAST(? AS NUMERIC) IS NOT NULL AND latitude IS NULL)
                                OR NOT is_affected_population
                                OR NOT is_target_population)
                        """, lugar.centroPoblado(), lugar.resguardo(),
                        lugar.latitud(), lugar.longitud(), proyectoId, municipioId,
                        lugar.resguardo(), lugar.latitud());

                jdbcTemplate.update("""
                        INSERT INTO project_locations (
                            project_id, municipality_id, populated_center, reservation,
                            latitude, longitude,
                            is_affected_population, is_target_population,
                            created_at, updated_at)
                        SELECT ?, ?, ?, ?, ?, ?, TRUE, TRUE,
                               CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
                         WHERE NOT EXISTS (
                            SELECT 1 FROM project_locations
                             WHERE project_id = ? AND municipality_id = ?)
                        """, proyectoId, municipioId, lugar.centroPoblado(), lugar.resguardo(),
                        lugar.latitud(), lugar.longitud(), proyectoId, municipioId);
            }
        }

        LOGGER.info("Cobertura territorial demo lista: {} proyectos publicados en {} lugares,"
                        + " {} con punto propio y el resto en el centro de su municipio.",
                proyectosEncontrados,
                DatosDemo.COBERTURAS_TERRITORIALES.stream()
                        .mapToInt(cobertura -> cobertura.lugares().size()).sum(),
                DatosDemo.COBERTURAS_TERRITORIALES.stream()
                        .flatMap(cobertura -> cobertura.lugares().stream())
                        .filter(DatosDemo.LugarDemo::tieneCoordenada)
                        .count());
    }

    /**
     * Repara una base demo creada antes de que se añadiera el bloque de nivel
     * superior. La guarda de yaSembrado() evita duplicar proyectos, pero también
     * debe dejar al día las cuentas que llegaron después.
     */
    private void asegurarPropietariosDemo() {
        Long administradorId = jdbcTemplate.queryForObject(
                "SELECT id FROM users WHERE lower(email) = lower(?)",
                Long.class, DatosDemo.CORREO_ADMINISTRADOR);
        Long rolAdministrador = jdbcTemplate.queryForObject(
                "SELECT id FROM roles WHERE name = ?",
                Long.class, RoleName.ADMINISTRADOR.name());

        marcarNivelSuperior(administradorId, administradorId);

        Instant creado = Instant.now().minus(Duration.ofDays(30));
        for (DatosDemo.PropietarioDemo propietario : DatosDemo.PROPIETARIOS) {
            List<Long> existentes = jdbcTemplate.query(
                    "SELECT id FROM users WHERE lower(email) = lower(?)",
                    (fila, numero) -> fila.getLong("id"), propietario.correo());
            long propietarioId;
            if (existentes.isEmpty()) {
                propietarioId = insertarUsuario(
                        propietario.correo(), propietario.nombre(),
                        passwordEncoder.encode(PASSWORD_ADMINISTRADOR), "aprobada",
                        administradorId, creado, creado);
            } else {
                propietarioId = existentes.getFirst();
            }

            jdbcTemplate.update("""
                    INSERT INTO user_roles (user_id, role_id, created_at, updated_at)
                    VALUES (?, ?, ?, ?)
                    ON CONFLICT DO NOTHING
                    """, propietarioId, rolAdministrador,
                    Timestamp.from(creado), Timestamp.from(creado));
            marcarNivelSuperior(propietarioId, administradorId);
        }
    }

    /**
     * El administrador se inserta directamente porque {@code UserEntity.registrar}
     * rechaza el rol ADMINISTRADOR por RN-002 y no existe otro camino de alta.
     * Cómo se crea el primer administrador en producción sigue sin definirse.
     */
    private long sembrarAdministrador(Map<RoleName, Long> roles, Instant inicioDeVentana) {
        Instant creado = inicioDeVentana.minus(Duration.ofDays(30));
        long id = insertarUsuario(
                DatosDemo.CORREO_ADMINISTRADOR,
                DatosDemo.NOMBRE_ADMINISTRADOR,
                passwordEncoder.encode(PASSWORD_ADMINISTRADOR),
                "aprobada",
                null,
                creado,
                creado);
        asignarRol(id, roles.get(RoleName.ADMINISTRADOR), creado);
        sembrarNivelSuperior(id, roles.get(RoleName.ADMINISTRADOR), creado);
        return id;
    }

    /**
     * Los tres propietarios del software, con datos genéricos.
     *
     * <p>Se marcan con SQL porque <em>no existe</em> ningún camino en el código
     * para conceder la marca, ni siquiera aquí: ese es justamente el control. En
     * producción se reemplazan ejecutando el script del README con los correos
     * reales, que llegarán al implementar el correo SMTP.
     *
     * <p>El primero es el administrador de demostración, que ya está creado; los
     * otros dos se crean marcados. El disparador exige que todos tengan rol
     * ADMINISTRADOR antes de confirmar la transacción.
     */
    private void sembrarNivelSuperior(long administradorId, Long rolAdministrador, Instant creado) {
        marcarNivelSuperior(administradorId, administradorId);

        // Administrador sin la marca: es la única forma de comprobar qué deja de
        // verse cuando no se es propietario.
        long normalId = insertarUsuario(
                DatosDemo.CORREO_ADMINISTRADOR_NORMAL,
                DatosDemo.NOMBRE_ADMINISTRADOR_NORMAL,
                passwordEncoder.encode(PASSWORD_ADMINISTRADOR),
                "aprobada",
                administradorId,
                creado,
                creado);
        asignarRol(normalId, rolAdministrador, creado);

        for (DatosDemo.PropietarioDemo propietario : DatosDemo.PROPIETARIOS) {
            long id = insertarUsuario(
                    propietario.correo(),
                    propietario.nombre(),
                    passwordEncoder.encode(PASSWORD_ADMINISTRADOR),
                    "aprobada",
                    administradorId,
                    creado,
                    creado);
            asignarRol(id, rolAdministrador, creado);
            marcarNivelSuperior(id, administradorId);
        }
    }

    private void marcarNivelSuperior(long usuarioId, long otorgadoPor) {
        jdbcTemplate.update("""
                UPDATE users
                SET superadmin = TRUE,
                    superadmin_granted_by = ?,
                    superadmin_granted_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """, otorgadoPor, usuarioId);
    }

    private List<Long> sembrarAutores(
            Map<RoleName, Long> roles,
            Map<String, Long> municipios,
            long administradorId,
            Instant inicioDeVentana) {

        List<Long> identificadores = new ArrayList<>();
        for (int indice = 0; indice < DatosDemo.AUTORES.size(); indice++) {
            DatosDemo.Autor autor = DatosDemo.AUTORES.get(indice);
            Instant creado = inicioDeVentana.minus(Duration.ofDays(28L - indice * 2L));

            // El dominio decide el estado inicial de la cuenta (RF-002): el
            // profesor queda pendiente, el estudiante nace aprobado.
            UserEntity plantilla = UserEntity.registrar(
                    autor.correo(), autor.nombre(), "hash-de-validacion", autor.rol());
            if (!autor.cuentaPendiente() && plantilla.getAccountStatus() == AccountStatus.PENDIENTE) {
                plantilla.aprobarCuenta(administradorId);
            }
            boolean pendiente = plantilla.getAccountStatus() == AccountStatus.PENDIENTE;

            // V3: `approved_by` queda nulo cuando la aprobación es automática
            // —el alta de estudiante— y solo se llena cuando la resolvió un
            // administrador, que es el caso del profesor aprobado.
            Long aprobadoPor = !pendiente && autor.rol() == RoleName.PROFESOR ? administradorId : null;

            long id = insertarUsuario(
                    autor.correo(),
                    autor.nombre(),
                    passwordEncoder.encode(PASSWORD_AUTORES),
                    pendiente ? "pendiente" : "aprobada",
                    aprobadoPor,
                    creado,
                    pendiente ? null : creado);
            asignarRol(id, roles.get(autor.rol()), creado);
            insertarPerfil(id, municipios.get(autor.municipio()), autor, creado);
            identificadores.add(id);
        }
        return identificadores;
    }

    private void sembrarProyectos(
            List<Long> autoresId,
            long administradorId,
            Map<String, Long> categorias,
            Map<String, Long> tipos,
            Map<String, Long> municipios,
            Instant inicioDeVentana) {

        Instant ahora = Instant.now();
        Map<Integer, Integer> consecutivoPorAno = new HashMap<>();
        // Las creaciones cubren toda la ventana para que la serie de doce meses
        // no tenga una cola vacía y el panel no parezca abandonado.
        long horasDePaso = (DIAS_DE_VENTANA * 24 - HORAS_DE_MARGEN) / DatosDemo.PROYECTOS.size();

        for (int indice = 0; indice < DatosDemo.PROYECTOS.size(); indice++) {
            DatosDemo.Proyecto plantilla = DatosDemo.PROYECTOS.get(indice);
            long autorId = autoresId.get(plantilla.indiceAutor());
            Instant creado = inicioDeVentana.plus(
                    Duration.ofHours(indice * horasDePaso + aleatorio.nextInt(24)));

            int ano = creado.atZone(ZoneOffset.UTC).getYear();
            int consecutivo = consecutivoPorAno.merge(ano, 1, Integer::sum);
            String codigo = String.format("PRY-%d-%04d", ano, consecutivo);

            List<Transicion> recorrido = recorridoHasta(plantilla.estadoFinal());
            ProjectEntity proyecto = construirYValidar(
                    plantilla, codigo, autorId, recorrido, municipios, categorias, tipos, ano);

            long proyectoId = insertarProyecto(proyecto, plantilla, creado, categorias, tipos, municipios);
            insertarAutorPrincipal(proyectoId, autorId, plantilla.indiceAutor(), creado);

            // Entre uno y siete días por transición, que es lo que tarda una
            // revisión de verdad. Solo se comprime cuando el proyecto es tan
            // reciente que ese ritmo no cabe antes de hoy; repartir en cambio
            // todo el tiempo disponible daría revisiones de dos meses y vaciaría
            // los primeros meses de la serie.
            long horasDisponibles = Duration.between(creado, ahora)
                    .minusHours(HORAS_DE_MARGEN).toHours() / (recorrido.size() + 1);
            long horasPorTransicion = Math.max(1,
                    Math.min(horasDisponibles, 24L * (1 + aleatorio.nextInt(7))));

            Instant momento = creado;
            insertarHistorial(proyectoId, autorId, null, ProjectStatus.BORRADOR, momento);
            ProjectStatus anterior = ProjectStatus.BORRADOR;
            for (Transicion transicion : recorrido) {
                momento = momento.plus(Duration.ofHours(horasPorTransicion));
                long responsable = transicion.actor() == ProjectStatus.Actor.AUTOR ? autorId : administradorId;
                insertarHistorial(proyectoId, responsable, anterior, transicion.destino(), momento);
                registrarEvidencia(proyectoId, autorId, administradorId, transicion.destino(), momento);
                anterior = transicion.destino();
            }

            if (indice < PROYECTOS_CON_ADJUNTOS) {
                sembrarAdjuntos(proyectoId, autorId, plantilla, creado);
            }
        }
    }

    /**
     * Construye el proyecto con la factoría y recorre el ciclo con
     * {@code cambiarEstado}: cualquier ruta ilegal aborta el sembrado.
     */
    private ProjectEntity construirYValidar(
            DatosDemo.Proyecto plantilla,
            String codigo,
            long autorId,
            List<Transicion> recorrido,
            Map<String, Long> municipios,
            Map<String, Long> categorias,
            Map<String, Long> tipos,
            int ano) {

        ProjectEntity proyecto = ProjectEntity.crearBorrador(codigo, autorId);
        proyecto.actualizarFicha(fichaDe(plantilla, categorias, tipos, municipios, ano), autorId);
        for (Transicion transicion : recorrido) {
            proyecto.cambiarEstado(transicion.destino(), transicion.actor());
        }
        return proyecto;
    }

    private FichaProyecto fichaDe(
            DatosDemo.Proyecto plantilla,
            Map<String, Long> categorias,
            Map<String, Long> tipos,
            Map<String, Long> municipios,
            int ano) {

        return new FichaProyecto(
                plantilla.titulo(),
                categorias.get(plantilla.claveCategoria()),
                tipos.get(plantilla.tipo()),
                municipios.get(plantilla.municipio()),
                TextosDeFicha.resumen(plantilla),
                plantilla.problema(),
                TextosDeFicha.justificacion(),
                TextosDeFicha.objetivoGeneral(plantilla),
                TextosDeFicha.objetivosEspecificos(),
                plantilla.metodologia(),
                TextosDeFicha.impacto(),
                plantilla.palabrasClave(),
                (short) ano);
    }

    /** Ruta mínima y legal desde `borrador` hasta el estado buscado. */
    private static List<Transicion> recorridoHasta(ProjectStatus destino) {
        List<Transicion> pasos = new ArrayList<>();
        switch (destino) {
            case BORRADOR -> {
                return pasos;
            }
            case ENVIADO -> pasos.add(new Transicion(ProjectStatus.ENVIADO, ProjectStatus.Actor.AUTOR));
            case RECHAZADO -> {
                pasos.add(new Transicion(ProjectStatus.ENVIADO, ProjectStatus.Actor.AUTOR));
                pasos.add(new Transicion(ProjectStatus.RECHAZADO, ProjectStatus.Actor.ADMINISTRADOR));
            }
            case DEVUELTO -> {
                pasos.add(new Transicion(ProjectStatus.ENVIADO, ProjectStatus.Actor.AUTOR));
                pasos.add(new Transicion(ProjectStatus.EN_REVISION, ProjectStatus.Actor.ADMINISTRADOR));
                pasos.add(new Transicion(ProjectStatus.DEVUELTO, ProjectStatus.Actor.ADMINISTRADOR));
            }
            case EN_REVISION -> {
                pasos.add(new Transicion(ProjectStatus.ENVIADO, ProjectStatus.Actor.AUTOR));
                pasos.add(new Transicion(ProjectStatus.EN_REVISION, ProjectStatus.Actor.ADMINISTRADOR));
            }
            case APROBADO -> {
                pasos.addAll(recorridoHasta(ProjectStatus.EN_REVISION));
                pasos.add(new Transicion(ProjectStatus.APROBADO, ProjectStatus.Actor.ADMINISTRADOR));
            }
            case PUBLICADO -> {
                pasos.addAll(recorridoHasta(ProjectStatus.APROBADO));
                pasos.add(new Transicion(ProjectStatus.PUBLICADO, ProjectStatus.Actor.ADMINISTRADOR));
            }
            case ARCHIVADO -> {
                pasos.addAll(recorridoHasta(ProjectStatus.ENVIADO));
                pasos.add(new Transicion(ProjectStatus.ARCHIVADO, ProjectStatus.Actor.ADMINISTRADOR));
            }
            default -> throw new IllegalStateException("Estado no contemplado: " + destino);
        }
        return pasos;
    }

    /**
     * Una decisión administrativa deja rastro: fila en `project_reviews` y,
     * cuando devuelve o rechaza, la observación que la explica (RN-008). Al
     * publicar se exige consentimiento aceptado (RN-006).
     *
     * <p>El consentimiento se siembra al <strong>enviar</strong> y no solo al
     * publicar, que es lo que hace el flujo real: el autor lo otorga al
     * diligenciar la ficha. Sembrarlo solo en los publicados dejaba los
     * {@code devuelto} sin él, y un devuelto sin consentimiento
     * <em>no se puede reenviar</em>: el {@code PUT} de la ficha responde 422
     * pidiendo {@code autorizaPublicacion}. La validación hacía lo correcto;
     * los datos eran los que no correspondían a ningún camino real, y estorbaban
     * justo a la prueba manual del reenvío.
     */
    private void registrarEvidencia(
            long proyectoId, long autorId, long administradorId, ProjectStatus estado, Instant momento) {

        switch (estado) {
            case ENVIADO -> insertarConsentimiento(proyectoId, autorId, momento);
            case DEVUELTO, RECHAZADO, APROBADO -> {
                insertarRevision(proyectoId, administradorId, estado.valorPersistido(), momento);
                if (estado != ProjectStatus.APROBADO) {
                    insertarObservacion(proyectoId, administradorId, TextosDeFicha.observacion(estado), momento);
                }
            }
            default -> {
                // Los demás estados no producen decisión formal. PUBLICADO ya
                // trae su consentimiento desde el envío.
            }
        }
    }

    private void sembrarAdjuntos(long proyectoId, long autorId, DatosDemo.Proyecto plantilla, Instant creado) {
        boolean publicado = plantilla.estadoFinal() == ProjectStatus.PUBLICADO;
        List<String> documentos = new ArrayList<>(List.of("documento-principal.pdf"));
        if (aleatorio.nextBoolean()) {
            documentos.add("anexo-metodologico.pdf");
        }
        if (publicado) {
            documentos.add("carta-de-autorizacion.pdf");
        }

        for (int posicion = 0; posicion < documentos.size(); posicion++) {
            String nombreOriginal = documentos.get(posicion);
            byte[] contenido = GeneradorDePdf.documento(plantilla.titulo(), List.of(
                    "Documento de demostración generado para " + nombreOriginal + ".",
                    "Planteamiento del problema. " + plantilla.problema(),
                    "Metodología. " + plantilla.metodologia(),
                    "Palabras clave: " + String.join(", ", plantilla.palabrasClave()) + "."));

            // Clave interna aleatoria: nunca el nombre que escribió el usuario.
            String clave = UUID.randomUUID().toString();
            almacenamiento.guardar(clave, contenido, "application/pdf");

            jdbcTemplate.update("""
                    INSERT INTO attachments (
                        project_id, uploaded_by, original_name, stored_name, content_type,
                        size, is_public, created_at, updated_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    proyectoId, autorId, nombreOriginal, clave, "application/pdf",
                    (long) contenido.length,
                    publicado && posicion == 0,
                    Timestamp.from(creado.plus(Duration.ofHours(posicion + 1L))),
                    Timestamp.from(creado.plus(Duration.ofHours(posicion + 1L))));
        }
    }

    /**
     * También repara bases demo creadas antes de V15. La selección de proyectos
     * y revisiones pertenece al sembrador; el módulo ODS recibe solo escalares y
     * conserva en sus propias tablas el origen humano de demostración.
     */
    private void asegurarOdsDeDemostracion() {
        List<ProyectoParaOds> proyectos = jdbcTemplate.query("""
                SELECT proyecto.id,
                       proyecto.owner_id,
                       categoria.slug AS categoria,
                       proyecto.title,
                       proyecto.created_at,
                       aprobacion.id AS revision_id,
                       aprobacion.reviewed_at
                FROM projects proyecto
                JOIN categories categoria ON categoria.id = proyecto.category_id
                LEFT JOIN LATERAL (
                    SELECT revision.id, revision.reviewed_at
                    FROM project_reviews revision
                    WHERE revision.project_id = proyecto.id
                      AND revision.decision = 'aprobado'
                    ORDER BY revision.reviewed_at DESC, revision.id DESC
                    LIMIT 1
                ) aprobacion ON proyecto.status IN ('aprobado', 'publicado')
                WHERE proyecto.title IS NOT NULL
                  AND btrim(proyecto.title) <> ''
                ORDER BY proyecto.id
                """, (fila, numero) -> new ProyectoParaOds(
                fila.getLong("id"),
                fila.getLong("owner_id"),
                fila.getString("categoria"),
                fila.getString("title"),
                fila.getTimestamp("created_at").toInstant(),
                fila.getObject("revision_id", Long.class),
                fila.getTimestamp("reviewed_at") == null
                        ? null : fila.getTimestamp("reviewed_at").toInstant()));

        for (ProyectoParaOds proyecto : proyectos) {
            long declaracionId = datosDemoDeOds.asegurarDeclaracionHumana(
                    proyecto.id(), proyecto.autorId(), proyecto.categoria(), proyecto.titulo(),
                    proyecto.creadoEl().plusSeconds(60));
            if (proyecto.revisionId() != null) {
                datosDemoDeOds.asegurarValidacionHumanaEnRevision(
                        declaracionId, proyecto.revisionId(), proyecto.revisadoEl());
            }
        }
    }

    private record ProyectoParaOds(
            long id,
            long autorId,
            String categoria,
            String titulo,
            Instant creadoEl,
            Long revisionId,
            Instant revisadoEl) {
    }

    private boolean taxonomiaSembrada() {
        Integer existentes = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM universities", Integer.class);
        return existentes != null && existentes > 0;
    }

    /**
     * Cada nodo se construye antes con su factoría de dominio: si un dato de
     * demostración violara un invariante, el sembrador falla sin escribir.
     */
    private void sembrarTaxonomia(Map<String, Long> municipiosPorCodigo) {
        for (DatosDeTaxonomiaDemo.Universidad universidad : DatosDeTaxonomiaDemo.UNIVERSIDADES) {
            Long municipioId = municipiosPorCodigo.get(universidad.municipio());
            UniversityEntity.crear(universidad.nombre(), universidad.sigla(), municipioId);
            Long universidadId = jdbcTemplate.queryForObject("""
                    INSERT INTO universities (municipality_id, name, acronym)
                    VALUES (?, ?, ?) RETURNING id
                    """, Long.class, municipioId, universidad.nombre(), universidad.sigla());

            for (DatosDeTaxonomiaDemo.Facultad facultad : universidad.facultades()) {
                FacultyEntity.crear(universidadId, facultad.nombre(), facultad.codigo());
                Long facultadId = jdbcTemplate.queryForObject("""
                        INSERT INTO faculties (university_id, name, code)
                        VALUES (?, ?, ?) RETURNING id
                        """, Long.class, universidadId, facultad.nombre(), facultad.codigo());

                for (DatosDeTaxonomiaDemo.Asignatura asignatura : facultad.asignaturas()) {
                    SubjectEntity.crear(facultadId, asignatura.nombre(), asignatura.codigo());
                    Long asignaturaId = jdbcTemplate.queryForObject("""
                            INSERT INTO subjects (faculty_id, name, code)
                            VALUES (?, ?, ?) RETURNING id
                            """, Long.class, facultadId, asignatura.nombre(), asignatura.codigo());

                    for (DatosDeTaxonomiaDemo.Grupo grupo : asignatura.grupos()) {
                        AcademicGroupEntity.crear(
                                asignaturaId, grupo.nombre(), grupo.codigo(), grupo.periodo());
                        jdbcTemplate.update("""
                                INSERT INTO academic_groups (subject_id, name, code, term)
                                VALUES (?, ?, ?, ?)
                                """, asignaturaId, grupo.nombre(), grupo.codigo(), grupo.periodo());
                    }
                }
            }
        }
    }

    /**
     * Desplaza las fechas de la demostración para que el envío más reciente
     * quede a un día de hoy.
     *
     * <p>El sembrado es idempotente, así que sus fechas son relativas al día en
     * que se sembró por primera vez y envejecen a partir de ahí: una base
     * levantada hace ocho meses enseña una bandeja donde todo lleva ocho meses
     * esperando, y los tramos de espera dejan de distinguir nada. Se desplaza el
     * conjunto entero por un mismo delta, así que la separación relativa entre
     * proyectos —que es lo que da variedad a la demostración— se conserva.
     *
     * <p>Es idempotente: ejecutarlo dos veces deja la base igual, porque el
     * delta se recalcula contra el mismo objetivo.
     */
    private void reanclarFechasAHoy() {
        // Se ancla en el asiento más reciente de todos, no en el último envío:
        // un proyecto ya publicado tiene asientos posteriores a su envío, y
        // anclar en el envío los empujaría al futuro.
        Instant asientoMasReciente = jdbcTemplate.queryForObject("""
                SELECT MAX(created_at) FROM project_status_history
                """, Timestamp.class) instanceof Timestamp marca ? marca.toInstant() : null;
        if (asientoMasReciente == null) {
            return;
        }

        Duration desplazamiento = Duration.between(
                asientoMasReciente, Instant.now().minus(Duration.ofDays(1)));
        // Un desplazamiento de horas no cambia ningún tramo y sí reescribiría
        // toda la base en cada arranque.
        if (desplazamiento.abs().toDays() < 1) {
            return;
        }

        String intervalo = desplazamiento.getSeconds() + " seconds";
        for (String tabla : List.of("projects", "project_status_history", "attachments")) {
            jdbcTemplate.update(
                    "UPDATE " + tabla + " SET created_at = created_at + ?::interval,"
                            + " updated_at = updated_at + ?::interval", intervalo, intervalo);
        }

        LOGGER.info("Fechas de demostración reancladas: desplazadas {} días.",
                desplazamiento.toDays());
    }

    /**
     * Acerca a hoy los envíos de la cola pendiente, repartidos cada
     * {@value #DIAS_ENTRE_PENDIENTES} días.
     *
     * <p>El desplazamiento global no basta: ancla el envío más reciente de
     * <em>cualquier</em> proyecto, y los pendientes caen en mitad de la ventana
     * de un año, así que todos acaban con meses de espera y la bandeja no
     * distingue entre lo que va en plazo y lo que lleva parado.
     *
     * <p>Además de mostrar la escala, es más verosímil: una cola de trabajo real
     * contiene lo enviado en las últimas semanas, no lo de hace ocho meses, que
     * a estas alturas ya estaría decidido.
     *
     * <p>Las fechas se <strong>reconstruyen en orden</strong>, no se desplazan
     * por un delta. Desplazar conserva el orden de partida, y si ese orden ya
     * venía roto —o se rompe por otra vía— el desplazamiento lo perpetúa sin que
     * nada lo delate; reconstruir no puede producir un historial desordenado
     * porque las fechas se derivan de la posición de cada asiento.
     */
    private void reanclarLaColaPendiente() {
        List<Long> pendientes = jdbcTemplate.queryForList("""
                SELECT proyecto.id
                FROM projects proyecto
                JOIN LATERAL (
                    SELECT MIN(created_at) AS primer_envio
                    FROM project_status_history historial
                    WHERE historial.project_id = proyecto.id AND historial.new_status = 'enviado'
                ) envio ON TRUE
                WHERE proyecto.status IN ('enviado', 'en_revision')
                ORDER BY envio.primer_envio DESC
                """, Long.class);

        int dias = DIAS_ENTRE_PENDIENTES;
        for (Long proyectoId : pendientes) {
            reconstruirFechasDe(proyectoId, dias);
            dias += DIAS_ENTRE_PENDIENTES;
        }

        LOGGER.info("Cola pendiente reanclada: {} proyectos entre {} y {} días de espera.",
                pendientes.size(), DIAS_ENTRE_PENDIENTES, dias - DIAS_ENTRE_PENDIENTES);
    }

    /**
     * Reescribe el historial del proyecto para que el primer envío quede a
     * {@code diasEsperando} de hoy y cada asiento posterior caiga un día después
     * del anterior, en el orden en que ocurrieron.
     */
    private void reconstruirFechasDe(Long proyectoId, int diasEsperando) {
        List<Long> asientos = jdbcTemplate.queryForList(
                "SELECT id FROM project_status_history WHERE project_id = ? ORDER BY id",
                Long.class, proyectoId);
        if (asientos.isEmpty()) {
            return;
        }

        // El envío es el ancla: de él sale el tiempo de espera que lee la bandeja.
        Long asientoDelEnvio = jdbcTemplate.queryForList("""
                SELECT id FROM project_status_history
                 WHERE project_id = ? AND new_status = 'enviado' ORDER BY id LIMIT 1
                """, Long.class, proyectoId).stream().findFirst().orElse(asientos.getFirst());
        int posicionDelEnvio = asientos.indexOf(asientoDelEnvio);

        Instant ahora = Instant.now();
        Instant envio = ahora.minus(Duration.ofDays(diasEsperando));

        // Lo anterior al envío retrocede un día por asiento. Lo posterior se
        // reparte dentro de lo que queda hasta hoy, no a un día fijo: con el
        // envío a tres días y varios asientos después, el paso fijo los
        // empujaría al futuro.
        int posteriores = asientos.size() - posicionDelEnvio - 1;
        Duration paso = posteriores > 0
                ? Duration.between(envio, ahora).dividedBy(posteriores + 1L)
                : Duration.ZERO;

        for (int posicion = 0; posicion < asientos.size(); posicion++) {
            Instant fecha = posicion <= posicionDelEnvio
                    ? envio.minus(Duration.ofDays(posicionDelEnvio - (long) posicion))
                    : envio.plus(paso.multipliedBy(posicion - (long) posicionDelEnvio));
            jdbcTemplate.update(
                    "UPDATE project_status_history SET created_at = ?, updated_at = ? WHERE id = ?",
                    Timestamp.from(fecha), Timestamp.from(fecha), asientos.get(posicion));
        }

        Instant creacion = envio.minus(Duration.ofDays(posicionDelEnvio + 1L));
        jdbcTemplate.update(
                "UPDATE projects SET created_at = ?, updated_at = ? WHERE id = ?",
                Timestamp.from(creacion), Timestamp.from(creacion), proyectoId);
        jdbcTemplate.update(
                "UPDATE attachments SET created_at = ?, updated_at = ? WHERE project_id = ?",
                Timestamp.from(creacion), Timestamp.from(creacion), proyectoId);
    }

    /**
     * Garantiza en bases ya sembradas que el ecosistema académico pertenezca
     * exclusivamente a la Universidad del Magdalena: completa facultades y
     * grupos faltantes de UNIMAGDALENA, normaliza perfiles y correos demo
     * antiguos, reubica proyectos en grupos de UNIMAGDALENA y retira las
     * universidades demo anteriores sin tocar la cobertura comunitaria.
     */
    private void consolidarSoloUniversidadDelMagdalena(Map<String, Long> municipiosPorCodigo) {
        asegurarTaxonomiaDeUnimagdalena(municipiosPorCodigo);

        Map<String, String> correosMigrados = Map.of(
                "camilo.barros@uniatlantico.edu.co", "camilo.barros@unimagdalena.edu.co",
                "yuliana.cantillo@uniguajira.edu.co", "yuliana.cantillo@unimagdalena.edu.co",
                "andres.pumarejo@unicesar.edu.co", "andres.pumarejo@unimagdalena.edu.co",
                "jhon.movilla@uninorte.edu.co", "jhon.movilla@unimagdalena.edu.co",
                "keila.epiayu@uniguajira.edu.co", "keila.epiayu@unimagdalena.edu.co",
                "sebastian.daza@unicesar.edu.co", "sebastian.daza@unimagdalena.edu.co",
                "rafael.zuleta@uniatlantico.edu.co", "rafael.zuleta@unimagdalena.edu.co",
                "norelis.brito@uniguajira.edu.co", "norelis.brito@unimagdalena.edu.co",
                "hernan.maestre@unicesar.edu.co", "hernan.maestre@unimagdalena.edu.co");

        for (Map.Entry<String, String> cambio : correosMigrados.entrySet()) {
            jdbcTemplate.update("""
                    UPDATE users
                       SET email = ?, updated_at = CURRENT_TIMESTAMP
                     WHERE lower(email) = lower(?)
                       AND NOT EXISTS (SELECT 1 FROM users u2 WHERE lower(u2.email) = lower(?))
                    """, cambio.getValue(), cambio.getKey(), cambio.getValue());
        }

        jdbcTemplate.update("""
                UPDATE profiles
                   SET institution = ?, updated_at = CURRENT_TIMESTAMP
                 WHERE institution IN (
                     'Universidad del Atlántico',
                     'Universidad de La Guajira',
                     'Universidad Popular del Cesar',
                     'Universidad del Norte')
                """, DatosDeTaxonomiaDemo.NOMBRE_UNIMAGDALENA);

        // Desacopla proyectos de universidades demo retiradas para que
        // asignarGrupoALosProyectosSinGrupo() los reasigne a UNIMAGDALENA.
        jdbcTemplate.update("""
                UPDATE projects
                   SET group_id = NULL
                 WHERE group_id IN (
                     SELECT grupo.id
                     FROM academic_groups grupo
                     JOIN subjects asignatura ON asignatura.id = grupo.subject_id
                     JOIN faculties facultad ON facultad.id = asignatura.faculty_id
                     JOIN universities universidad ON universidad.id = facultad.university_id
                     WHERE universidad.acronym IN ('UNIATLANTICO', 'UNIGUAJIRA', 'UNICESAR'))
                """);

        jdbcTemplate.update("""
                DELETE FROM academic_groups grupo
                 USING subjects asignatura, faculties facultad, universities universidad
                 WHERE grupo.subject_id = asignatura.id
                   AND asignatura.faculty_id = facultad.id
                   AND facultad.university_id = universidad.id
                   AND universidad.acronym IN ('UNIATLANTICO', 'UNIGUAJIRA', 'UNICESAR')
                   AND NOT EXISTS (SELECT 1 FROM projects p WHERE p.group_id = grupo.id)
                """);

        jdbcTemplate.update("""
                DELETE FROM subjects asignatura
                 USING faculties facultad, universities universidad
                 WHERE asignatura.faculty_id = facultad.id
                   AND facultad.university_id = universidad.id
                   AND universidad.acronym IN ('UNIATLANTICO', 'UNIGUAJIRA', 'UNICESAR')
                   AND NOT EXISTS (SELECT 1 FROM academic_groups g WHERE g.subject_id = asignatura.id)
                """);

        jdbcTemplate.update("""
                DELETE FROM faculties facultad
                 USING universities universidad
                 WHERE facultad.university_id = universidad.id
                   AND universidad.acronym IN ('UNIATLANTICO', 'UNIGUAJIRA', 'UNICESAR')
                   AND NOT EXISTS (SELECT 1 FROM subjects s WHERE s.faculty_id = facultad.id)
                """);

        jdbcTemplate.update("""
                DELETE FROM universities universidad
                 WHERE universidad.acronym IN ('UNIATLANTICO', 'UNIGUAJIRA', 'UNICESAR')
                   AND NOT EXISTS (SELECT 1 FROM faculties f WHERE f.university_id = universidad.id)
                """);
    }

    private void asegurarTaxonomiaDeUnimagdalena(Map<String, Long> municipiosPorCodigo) {
        DatosDeTaxonomiaDemo.Universidad unimag = DatosDeTaxonomiaDemo.UNIMAGDALENA;
        Long municipioId = municipiosPorCodigo.get(unimag.municipio());

        List<Long> universidades = jdbcTemplate.queryForList(
                "SELECT id FROM universities WHERE acronym = ?",
                Long.class, unimag.sigla());
        long universidadId;
        if (universidades.isEmpty()) {
            UniversityEntity.crear(unimag.nombre(), unimag.sigla(), municipioId);
            universidadId = jdbcTemplate.queryForObject("""
                    INSERT INTO universities (municipality_id, name, acronym)
                    VALUES (?, ?, ?) RETURNING id
                    """, Long.class, municipioId, unimag.nombre(), unimag.sigla());
        } else {
            universidadId = universidades.getFirst();
        }

        for (DatosDeTaxonomiaDemo.Facultad facultad : unimag.facultades()) {
            List<Long> facultades = jdbcTemplate.queryForList(
                    "SELECT id FROM faculties WHERE university_id = ? AND code = ?",
                    Long.class, universidadId, facultad.codigo());
            long facultadId;
            if (facultades.isEmpty()) {
                FacultyEntity.crear(universidadId, facultad.nombre(), facultad.codigo());
                facultadId = jdbcTemplate.queryForObject("""
                        INSERT INTO faculties (university_id, name, code)
                        VALUES (?, ?, ?) RETURNING id
                        """, Long.class, universidadId, facultad.nombre(), facultad.codigo());
            } else {
                facultadId = facultades.getFirst();
            }

            for (DatosDeTaxonomiaDemo.Asignatura asignatura : facultad.asignaturas()) {
                List<Long> asignaturas = jdbcTemplate.queryForList(
                        "SELECT id FROM subjects WHERE faculty_id = ? AND code = ?",
                        Long.class, facultadId, asignatura.codigo());
                long asignaturaId;
                if (asignaturas.isEmpty()) {
                    SubjectEntity.crear(facultadId, asignatura.nombre(), asignatura.codigo());
                    asignaturaId = jdbcTemplate.queryForObject("""
                            INSERT INTO subjects (faculty_id, name, code)
                            VALUES (?, ?, ?) RETURNING id
                            """, Long.class, facultadId, asignatura.nombre(), asignatura.codigo());
                } else {
                    asignaturaId = asignaturas.getFirst();
                }

                for (DatosDeTaxonomiaDemo.Grupo grupo : asignatura.grupos()) {
                    List<Long> grupos = jdbcTemplate.queryForList(
                            "SELECT id FROM academic_groups WHERE subject_id = ? AND code = ? AND term = ?",
                            Long.class, asignaturaId, grupo.codigo(), grupo.periodo());
                    if (grupos.isEmpty()) {
                        AcademicGroupEntity.crear(
                                asignaturaId, grupo.nombre(), grupo.codigo(), grupo.periodo());
                        jdbcTemplate.update("""
                                INSERT INTO academic_groups (subject_id, name, code, term)
                                VALUES (?, ?, ?, ?)
                                """, asignaturaId, grupo.nombre(), grupo.codigo(), grupo.periodo());
                    }
                }
            }
        }
    }

    /**
     * Ancla cada proyecto sin grupo a la facultad de la Universidad del
     * Magdalena afín a su categoría. Solo toca {@code group_id} nulos: es
     * idempotente y mantiene intacta la cobertura comunitaria del proyecto.
     */
    private void asignarGrupoALosProyectosSinGrupo() {
        DatosDeTaxonomiaDemo.Universidad unimag = DatosDeTaxonomiaDemo.UNIMAGDALENA;

        Map<String, List<Long>> gruposPorFacultad = new HashMap<>();
        jdbcTemplate.query("""
                SELECT grupo.id, facultad.code
                FROM academic_groups grupo
                JOIN subjects asignatura ON asignatura.id = grupo.subject_id
                JOIN faculties facultad ON facultad.id = asignatura.faculty_id
                JOIN universities universidad ON universidad.id = facultad.university_id
                WHERE universidad.acronym = ?
                ORDER BY asignatura.code, grupo.code, grupo.term
                """, fila -> {
            gruposPorFacultad
                    .computeIfAbsent(fila.getString("code"), clave -> new ArrayList<>())
                    .add(fila.getLong("id"));
        }, unimag.sigla());

        List<long[]> asignaciones = new ArrayList<>();
        jdbcTemplate.query("""
                SELECT proyecto.id, categoria.slug
                FROM projects proyecto
                LEFT JOIN categories categoria ON categoria.id = proyecto.category_id
                WHERE proyecto.group_id IS NULL
                """, fila -> {
            long proyectoId = fila.getLong("id");
            String slugCategoria = fila.getString("slug");
            String facultadPorDefecto = unimag.facultades().getFirst().codigo();
            String facultad = slugCategoria == null
                    ? facultadPorDefecto
                    : unimag.facultadPorCategoria().getOrDefault(slugCategoria, facultadPorDefecto);
            List<Long> candidatos = gruposPorFacultad.get(facultad);
            if (candidatos == null || candidatos.isEmpty()) {
                return;
            }
            // Reparto estable: el mismo proyecto cae siempre en el mismo grupo.
            asignaciones.add(new long[] {
                    proyectoId, candidatos.get((int) (proyectoId % candidatos.size()))});
        });

        for (long[] asignacion : asignaciones) {
            jdbcTemplate.update(
                    "UPDATE projects SET group_id = ? WHERE id = ?", asignacion[1], asignacion[0]);
        }
    }

    /**
     * Asigna los profesores tutores de la Universidad del Magdalena a los
     * perfiles y proyectos de los estudiantes que todavía no tienen tutor. Solo
     * toca {@code tutor_id IS NULL}, por lo que es idempotente y también
     * actualiza bases ya sembradas antes de V34/V35.
     */
    private void asignarTutoresALosProyectosDeEstudiantes() {
        Map<String, List<String>> estudiantesPorTutor = Map.of(
                "marta.villalba@unimagdalena.edu.co", List.of(
                        "laura.meza@unimagdalena.edu.co",
                        "daniela.ospino@unimagdalena.edu.co",
                        "andres.pumarejo@unimagdalena.edu.co",
                        "sebastian.daza@unimagdalena.edu.co"),
                "rafael.zuleta@unimagdalena.edu.co", List.of(
                        "camilo.barros@unimagdalena.edu.co",
                        "jhon.movilla@unimagdalena.edu.co",
                        "yuliana.cantillo@unimagdalena.edu.co",
                        "keila.epiayu@unimagdalena.edu.co"));

        int proyectosActualizados = 0;
        int perfilesActualizados = 0;
        for (Map.Entry<String, List<String>> entrada : estudiantesPorTutor.entrySet()) {
            List<Long> tutores = jdbcTemplate.queryForList(
                    "SELECT id FROM users WHERE lower(email) = lower(?)",
                    Long.class, entrada.getKey());
            if (tutores.isEmpty()) {
                continue;
            }
            long tutorId = tutores.getFirst();
            for (String correoEstudiante : entrada.getValue()) {
                perfilesActualizados += jdbcTemplate.update("""
                        UPDATE profiles perfil
                           SET tutor_id = ?
                          FROM users estudiante
                         WHERE perfil.user_id = estudiante.id
                           AND lower(estudiante.email) = lower(?)
                           AND perfil.tutor_id IS NULL
                           AND perfil.user_id <> ?
                        """, tutorId, correoEstudiante, tutorId);

                proyectosActualizados += jdbcTemplate.update("""
                        UPDATE projects proyecto
                           SET tutor_id = ?
                          FROM users autor
                         WHERE proyecto.owner_id = autor.id
                           AND lower(autor.email) = lower(?)
                           AND proyecto.tutor_id IS NULL
                           AND proyecto.owner_id <> ?
                        """, tutorId, correoEstudiante, tutorId);
            }
        }
        if (proyectosActualizados > 0 || perfilesActualizados > 0) {
            LOGGER.info("Tutores demo asignados a {} perfiles y {} proyectos de estudiantes.",
                    perfilesActualizados, proyectosActualizados);
        }
    }

    /**
     * {@code approved_at} se fija en el propio INSERT: la restricción
     * {@code ck_users_approval_resuelta} exige que toda cuenta ya resuelta lleve
     * su fecha, así que rellenarla después con un UPDATE llega tarde.
     */
    private long insertarUsuario(
            String correo, String nombre, String hash, String estadoCuenta,
            Long aprobadoPor, Instant creado, Instant aprobado) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO users (
                    email, full_name, password_hash, active, account_status,
                    approved_by, approved_at, created_at, updated_at)
                VALUES (?, ?, ?, TRUE, ?, ?, ?, ?, ?)
                RETURNING id
                """,
                Long.class, correo, nombre, hash, estadoCuenta, aprobadoPor,
                aprobado == null ? null : Timestamp.from(aprobado),
                Timestamp.from(creado), Timestamp.from(creado));
    }

    private void asignarRol(long usuarioId, Long rolId, Instant creado) {
        jdbcTemplate.update("""
                INSERT INTO user_roles (user_id, role_id, created_at, updated_at)
                VALUES (?, ?, ?, ?)
                """, usuarioId, rolId, Timestamp.from(creado), Timestamp.from(creado));
    }

    private void insertarPerfil(long usuarioId, Long municipioId, DatosDemo.Autor autor, Instant creado) {
        jdbcTemplate.update("""
                INSERT INTO profiles (
                    user_id, municipality_id, institution, academic_program, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """, usuarioId, municipioId, autor.institucion(), autor.programa(),
                Timestamp.from(creado), Timestamp.from(creado));
    }

    /**
     * Se usa un {@code PreparedStatementCreator} y no la forma corta con
     * varargs porque {@code specific_objectives} y {@code keywords} son
     * {@code text[]}: el controlador de PostgreSQL no infiere el tipo desde un
     * {@code String[]} y hay que construir el arreglo con la conexión.
     */
    private long insertarProyecto(
            ProjectEntity proyecto,
            DatosDemo.Proyecto plantilla,
            Instant creado,
            Map<String, Long> categorias,
            Map<String, Long> tipos,
            Map<String, Long> municipios) {

        String sentencia = """
                INSERT INTO projects (
                    code, title, category_id, project_type_id, owner_id, municipality_id, status,
                    summary, problem_statement, justification, general_objective, specific_objectives,
                    methodology, impact, keywords, year, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                RETURNING id
                """;

        Long id = jdbcTemplate.query(conexion -> {
            PreparedStatement sentenciaPreparada = conexion.prepareStatement(sentencia);
            sentenciaPreparada.setString(1, proyecto.getCode());
            sentenciaPreparada.setString(2, proyecto.getTitle());
            sentenciaPreparada.setLong(3, categorias.get(plantilla.claveCategoria()));
            sentenciaPreparada.setLong(4, tipos.get(plantilla.tipo()));
            sentenciaPreparada.setLong(5, proyecto.getOwnerId());
            sentenciaPreparada.setLong(6, municipios.get(plantilla.municipio()));
            sentenciaPreparada.setString(7, proyecto.getStatus().valorPersistido());
            sentenciaPreparada.setString(8, proyecto.getSummary());
            sentenciaPreparada.setString(9, proyecto.getProblemStatement());
            sentenciaPreparada.setString(10, proyecto.getJustification());
            sentenciaPreparada.setString(11, proyecto.getGeneralObjective());
            sentenciaPreparada.setArray(12, conexion.createArrayOf(
                    "text", proyecto.getSpecificObjectives().toArray()));
            sentenciaPreparada.setString(13, proyecto.getMethodology());
            sentenciaPreparada.setString(14, proyecto.getImpact());
            sentenciaPreparada.setArray(15, conexion.createArrayOf(
                    "text", proyecto.getKeywords().toArray()));
            sentenciaPreparada.setShort(16, proyecto.getYear());
            sentenciaPreparada.setTimestamp(17, Timestamp.from(creado));
            sentenciaPreparada.setTimestamp(18, Timestamp.from(creado));
            return sentenciaPreparada;
        }, resultado -> resultado.next() ? resultado.getLong(1) : null);

        if (id == null) {
            throw new IllegalStateException("La inserción del proyecto no devolvió identificador");
        }
        return id;
    }

    private void insertarAutorPrincipal(long proyectoId, long autorId, int indiceAutor, Instant creado) {
        jdbcTemplate.update("""
                INSERT INTO project_authors (
                    project_id, user_id, author_name, is_principal, created_at, updated_at)
                VALUES (?, ?, ?, TRUE, ?, ?)
                """, proyectoId, autorId, DatosDemo.AUTORES.get(indiceAutor).nombre(),
                Timestamp.from(creado), Timestamp.from(creado));
    }

    private void insertarHistorial(
            long proyectoId, long responsableId, ProjectStatus anterior, ProjectStatus nuevo, Instant momento) {
        jdbcTemplate.update("""
                INSERT INTO project_status_history (
                    project_id, changed_by, previous_status, new_status, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """, proyectoId, responsableId,
                anterior == null ? null : anterior.valorPersistido(),
                nuevo.valorPersistido(),
                Timestamp.from(momento), Timestamp.from(momento));
    }

    private void insertarRevision(long proyectoId, long revisorId, String decision, Instant momento) {
        jdbcTemplate.update("""
                INSERT INTO project_reviews (
                    project_id, reviewer_id, decision, reviewed_at, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """, proyectoId, revisorId, decision,
                Timestamp.from(momento), Timestamp.from(momento), Timestamp.from(momento));
    }

    private void insertarObservacion(long proyectoId, long autorId, String contenido, Instant momento) {
        jdbcTemplate.update("""
                INSERT INTO project_observations (
                    project_id, author_id, content, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?)
                """, proyectoId, autorId, contenido, Timestamp.from(momento), Timestamp.from(momento));
    }

    /**
     * El {@code ON CONFLICT} no tapa un fallo: hoy ningún recorrido pasa dos
     * veces por «enviado», pero el día que alguien añada uno que sí —un devuelto
     * que se reenvía, que es un camino real— la tabla tiene UNIQUE por proyecto
     * y el sembrador entero reventaría al arrancar.
     */
    private void insertarConsentimiento(long proyectoId, long autorId, Instant momento) {
        jdbcTemplate.update("""
                INSERT INTO publication_consents (
                    project_id, accepted_by, accepted, consent_version, created_at, updated_at)
                VALUES (?, ?, TRUE, ?, ?, ?)
                ON CONFLICT (project_id) DO NOTHING
                """, proyectoId, autorId, DatosDemo.CONSENT_VERSION,
                Timestamp.from(momento), Timestamp.from(momento));
    }

    /**
     * Deja un par de análisis ya completados para poder <em>ver</em> la pantalla.
     *
     * <p>Sin clave de proveedor no hay forma de generar uno de verdad, y una
     * pantalla que solo se puede mirar vacía no se puede juzgar. Se siembran los
     * dos casos que importan: uno que sale limpio y otro con una dimensión sin
     * material y otra sin seguridad, que es el que de verdad hay que saber leer.
     *
     * <p>El modelo se llama {@code demostracion-sin-proveedor} <strong>a
     * propósito</strong>: la pantalla enseña ese nombre, así que nadie puede
     * confundir esto con la salida de un modelo real. Y las citas apuntan a
     * campos que el proyecto tiene de verdad, para que pulsar y comprobar
     * funcione igual que funcionará con un proveedor conectado.
     */
    private void sembrarAnalisisDeDemostracion() {
        // Se pregunta por LA MARCA de demostración, no por cualquier fila: un
        // análisis real lanzado a mano no debe impedir que se siembren estos.
        Integer existentes = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM project_analyses WHERE model = ?",
                Integer.class, TextosDeAnalisisDemo.MODELO);
        if (existentes != null && existentes > 0) {
            return;
        }

        List<Long> enCola = jdbcTemplate.queryForList("""
                SELECT id FROM projects
                WHERE status IN ('enviado', 'en_revision')
                ORDER BY id
                LIMIT 2
                """, Long.class);

        boolean limpio = true;
        for (Long proyectoId : enCola) {
            insertarAnalisis(proyectoId, limpio);
            limpio = false;
        }
        if (!enCola.isEmpty()) {
            LOGGER.info("Sembrados {} análisis de demostración.", enCola.size());
        }
    }

    private void insertarAnalisis(long proyectoId, boolean limpio) {
        // Solo se cita lo que el proyecto tiene relleno: una cita a un campo
        // vacío sería exactamente lo que el verificador existe para tumbar.
        List<String> campos = new ArrayList<>();
        jdbcTemplate.query("""
                SELECT title, summary, methodology, impact FROM projects WHERE id = ?
                """, fila -> {
            campos.add("titulo");
            if (fila.getString("summary") != null) {
                campos.add("resumen");
            }
            if (fila.getString("methodology") != null) {
                campos.add("metodologia");
            }
            if (fila.getString("impact") != null) {
                campos.add("impacto");
            }
        }, proyectoId);

        Instant terminado = Instant.now().minus(Duration.ofHours(limpio ? 3 : 20));
        jdbcTemplate.update("""
                INSERT INTO project_analyses (
                    project_id, status, result_json, model, model_version, prompt_version,
                    input_units, output_units, duration_ms, started_at, finished_at,
                    created_at, updated_at)
                VALUES (?, 'completado', ?::jsonb, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                proyectoId,
                TextosDeAnalisisDemo.rubrica(limpio, campos),
                TextosDeAnalisisDemo.MODELO,
                TextosDeAnalisisDemo.MODELO,
                TextosDeAnalisisDemo.VERSION_DEL_PROMPT,
                limpio ? 8_420 : 11_930,
                limpio ? 1_310 : 1_880,
                limpio ? 42_000 : 58_000,
                Timestamp.from(terminado.minus(Duration.ofSeconds(limpio ? 42 : 58))),
                Timestamp.from(terminado),
                Timestamp.from(terminado), Timestamp.from(terminado));
    }

    /**
     * Rellena la campana, que en demostración salía siempre vacía.
     *
     * <p>No es un fallo del código de notificaciones: se generan como efecto de
     * las transiciones, y el sembrador escribe los proyectos con SQL directo
     * —tiene que hacerlo, porque necesita fecharlos en el pasado—, así que
     * ninguna transición llega a ocurrir. El resultado era una campana vacía
     * imposible de juzgar.
     *
     * <p>Se derivan del historial y de las observaciones que ya están sembrados,
     * no se inventan: cada aviso corresponde a un hecho que de verdad consta en
     * la base, con su misma fecha. Y se marcan como leídas las más antiguas para
     * que el conteo de no leídas sea un número creíble y no la lista entera.
     */
    private void sembrarNotificacionesDeDemostracion() {
        // Sin guarda global a propósito. La había —«si existe alguna, no
        // siembres»— y bastaba UNA notificación suelta, de cualquier clic real,
        // para que no se sembrara nada y la campana del administrador siguiera
        // vacía. Cada inserción trae ahora su propio NOT EXISTS: se puede
        // ejecutar las veces que haga falta y solo añade lo que falta.

        // Al autor: cada decisión sobre su proyecto.
        jdbcTemplate.update("""
                INSERT INTO user_notifications (
                    recipient_id, type, project_id, created_at, updated_at)
                SELECT proyecto.owner_id,
                       CASE historial.new_status
                           WHEN 'devuelto'  THEN 'proyecto_devuelto'
                           WHEN 'aprobado'  THEN 'proyecto_aprobado'
                           WHEN 'rechazado' THEN 'proyecto_rechazado'
                           WHEN 'publicado' THEN 'proyecto_publicado'
                       END,
                       proyecto.id, historial.created_at, historial.created_at
                FROM project_status_history historial
                JOIN projects proyecto ON proyecto.id = historial.project_id
                WHERE historial.new_status IN
                      ('devuelto', 'aprobado', 'rechazado', 'publicado')
                  AND NOT EXISTS (
                      SELECT 1 FROM user_notifications ya
                      WHERE ya.recipient_id = proyecto.owner_id
                        AND ya.project_id = proyecto.id
                        AND ya.created_at = historial.created_at
                  )
                """);

        // Al autor: cada observación que le dejaron.
        jdbcTemplate.update("""
                INSERT INTO user_notifications (
                    recipient_id, type, project_id, created_at, updated_at)
                SELECT proyecto.owner_id, 'observacion_nueva', proyecto.id,
                       observacion.created_at, observacion.created_at
                FROM project_observations observacion
                JOIN projects proyecto ON proyecto.id = observacion.project_id
                WHERE NOT EXISTS (
                    SELECT 1 FROM user_notifications ya
                    WHERE ya.recipient_id = proyecto.owner_id
                      AND ya.project_id = proyecto.id
                      AND ya.type = 'observacion_nueva'
                      AND ya.created_at = observacion.created_at
                )
                """);

        // Al administrador: lo que entró a la bandeja y sigue esperando.
        jdbcTemplate.update("""
                INSERT INTO user_notifications (
                    recipient_id, type, project_id, created_at, updated_at)
                SELECT administrador.user_id, 'proyecto_en_bandeja', proyecto.id,
                       proyecto.updated_at, proyecto.updated_at
                FROM projects proyecto
                CROSS JOIN (
                    SELECT ur.user_id FROM user_roles ur
                    JOIN roles r ON r.id = ur.role_id
                    WHERE r.name = 'ADMINISTRADOR'
                ) administrador
                WHERE proyecto.status IN ('enviado', 'en_revision')
                  AND NOT EXISTS (
                      SELECT 1 FROM user_notifications ya
                      WHERE ya.recipient_id = administrador.user_id
                        AND ya.project_id = proyecto.id
                        AND ya.type = 'proyecto_en_bandeja'
                  )
                """);

        // Al profesor tutor: proyectos de sus estudiantes pendientes de revisión.
        jdbcTemplate.update("""
                INSERT INTO user_notifications (
                    recipient_id, type, project_id, created_at, updated_at)
                SELECT proyecto.tutor_id, 'proyecto_en_bandeja', proyecto.id,
                       proyecto.updated_at, proyecto.updated_at
                FROM projects proyecto
                WHERE proyecto.tutor_id IS NOT NULL
                  AND proyecto.tutor_id <> proyecto.owner_id
                  AND proyecto.status IN ('enviado', 'en_revision')
                  AND NOT EXISTS (
                      SELECT 1 FROM user_notifications ya
                      WHERE ya.recipient_id = proyecto.tutor_id
                        AND ya.project_id = proyecto.id
                        AND ya.type = 'proyecto_en_bandeja'
                  )
                """);

        // Al nivel superior: las decisiones que todavía puede deshacer.
        jdbcTemplate.update("""
                INSERT INTO user_notifications (
                    recipient_id, type, project_id, created_at, updated_at)
                SELECT superior.id, 'decision_reversible', proyecto.id,
                       historial.created_at, historial.created_at
                FROM project_status_history historial
                JOIN projects proyecto ON proyecto.id = historial.project_id
                CROSS JOIN (SELECT id FROM users WHERE superadmin = TRUE) superior
                WHERE historial.new_status IN ('aprobado', 'rechazado')
                  AND historial.changed_by <> superior.id
                  AND NOT EXISTS (
                      SELECT 1 FROM user_notifications ya
                      WHERE ya.recipient_id = superior.id
                        AND ya.project_id = proyecto.id
                        AND ya.type = 'decision_reversible'
                  )
                """);

        // Lo viejo se da por leído: una campana con cuarenta sin leer no dice
        // nada, y lo que hay que poder juzgar es el conteo.
        jdbcTemplate.update("""
                UPDATE user_notifications
                SET read_at = created_at + INTERVAL '1 hour'
                WHERE created_at < now() - INTERVAL '20 days'
                """);

        Integer total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_notifications", Integer.class);
        LOGGER.info("Notificaciones de demostración: {} en total.", total);
    }

    private Map<String, Long> catalogo(String consulta) {
        Map<String, Long> catalogo = new HashMap<>();
        jdbcTemplate.query(consulta, fila -> {
            catalogo.put(fila.getString(1), fila.getLong(2));
        });
        return catalogo;
    }

    private record Transicion(ProjectStatus destino, ProjectStatus.Actor actor) {
    }

    /** Redacción de la ficha a partir de los datos específicos de cada proyecto. */
    private static final class TextosDeFicha {

        private TextosDeFicha() {
        }

        static String resumen(DatosDemo.Proyecto plantilla) {
            return "El proyecto aborda la siguiente situación en el Caribe colombiano: "
                    + plantilla.problema()
                    + " La propuesta plantea una intervención acotada, verificable y ejecutable en el marco "
                    + "de un semestre académico, con resultados transferibles a municipios con condiciones "
                    + "similares.";
        }

        static String justificacion() {
            return "Atender esta situación es pertinente porque afecta de forma directa a la población del "
                    + "territorio y porque la información disponible hoy es insuficiente para tomar decisiones. "
                    + "El trabajo aporta evidencia propia y deja capacidad instalada en la institución.";
        }

        static String objetivoGeneral(DatosDemo.Proyecto plantilla) {
            return "Desarrollar la propuesta «" + plantilla.titulo() + "» generando evidencia verificable "
                    + "sobre el problema identificado y recomendaciones aplicables por las entidades "
                    + "competentes.";
        }

        static List<String> objetivosEspecificos() {
            return List.of(
                    "Caracterizar la situación actual mediante levantamiento primario de información.",
                    "Aplicar la metodología propuesta y documentar los resultados obtenidos.",
                    "Formular recomendaciones dirigidas a los actores del territorio.");
        }

        static String impacto() {
            return "Se espera aportar información verificable para la toma de decisiones locales y dejar "
                    + "instrumentos reutilizables por otras instituciones de la región.";
        }

        static String observacion(ProjectStatus estado) {
            return estado == ProjectStatus.DEVUELTO
                    ? "La formulación es pertinente, pero el cronograma y el presupuesto no están "
                        + "desarrollados y los objetivos específicos no son verificables tal como están "
                        + "redactados. Se devuelve para ajuste de esos dos puntos."
                    : "La propuesta no cumple los criterios de pertinencia regional ni aporta formulación "
                        + "metodológica suficiente para su evaluación. Se rechaza.";
        }
    }
}
