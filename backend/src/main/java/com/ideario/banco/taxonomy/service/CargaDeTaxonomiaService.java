package com.ideario.banco.taxonomy.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ideario.banco.geo.service.MunicipioService;
import com.ideario.banco.shared.error.ValidationError;
import com.ideario.banco.shared.security.UsuarioAutenticado;
import com.ideario.banco.taxonomy.api.CargaDeTaxonomia;
import com.ideario.banco.taxonomy.api.CargaDeTaxonomia.AsignaturaCarga;
import com.ideario.banco.taxonomy.api.CargaDeTaxonomia.FacultadCarga;
import com.ideario.banco.taxonomy.api.CargaDeTaxonomia.GrupoCarga;
import com.ideario.banco.taxonomy.api.CargaDeTaxonomia.UniversidadCarga;
import com.ideario.banco.taxonomy.api.ResultadoDeCarga;
import com.ideario.banco.taxonomy.api.ResultadoDeCarga.NivelDeCarga;
import com.ideario.banco.taxonomy.domain.AcademicGroupEntity;
import com.ideario.banco.taxonomy.domain.FacultyEntity;
import com.ideario.banco.taxonomy.domain.SubjectEntity;
import com.ideario.banco.taxonomy.domain.TaxonomyImportEntity;
import com.ideario.banco.taxonomy.domain.UniversityEntity;
import com.ideario.banco.taxonomy.repository.AcademicGroupRepository;
import com.ideario.banco.taxonomy.repository.FacultyRepository;
import com.ideario.banco.taxonomy.repository.SubjectRepository;
import com.ideario.banco.taxonomy.repository.TaxonomyImportRepository;
import com.ideario.banco.taxonomy.repository.UniversityRepository;
import com.ideario.banco.user.domain.RoleName;
import com.ideario.banco.user.service.CuentaAutenticable;
import com.ideario.banco.user.service.CuentaService;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Carga masiva de la taxonomía por JSON oficial.
 *
 * <p>La simulación y la aplicación recorren exactamente el mismo camino de
 * clasificación —crear, actualizar, desactivar, sin cambios— y solo difieren
 * en si escriben. Así lo que la simulación anuncia es, por construcción, lo
 * que la aplicación hace.
 *
 * <p>El estado actual se carga completo en memoria antes de comparar: la
 * taxonomía es un conjunto acotado (tope {@link #MAXIMO_DE_NODOS}) y esa es la
 * forma de que la operación no dependa del orden ni haga una consulta por nodo.
 */
@Service
public class CargaDeTaxonomiaService {

    /**
     * Tope de nodos por carga. La profundidad ya está fijada por el contrato
     * (cuatro niveles) y el cuerpo por el filtro de 1 MB; este límite acota la
     * anchura para que ninguna carga desmedida agote memoria ni transacción.
     */
    static final int MAXIMO_DE_NODOS = 10_000;

    private final UniversityRepository universityRepository;
    private final FacultyRepository facultyRepository;
    private final SubjectRepository subjectRepository;
    private final AcademicGroupRepository academicGroupRepository;
    private final TaxonomyImportRepository taxonomyImportRepository;
    private final MunicipioService municipioService;
    private final CuentaService cuentaService;
    private final PasswordEncoder passwordEncoder;
    private final ObjectMapper objectMapper;

    public CargaDeTaxonomiaService(
            UniversityRepository universityRepository,
            FacultyRepository facultyRepository,
            SubjectRepository subjectRepository,
            AcademicGroupRepository academicGroupRepository,
            TaxonomyImportRepository taxonomyImportRepository,
            MunicipioService municipioService,
            CuentaService cuentaService,
            PasswordEncoder passwordEncoder,
            ObjectMapper objectMapper) {
        this.universityRepository = universityRepository;
        this.facultyRepository = facultyRepository;
        this.subjectRepository = subjectRepository;
        this.academicGroupRepository = academicGroupRepository;
        this.taxonomyImportRepository = taxonomyImportRepository;
        this.municipioService = municipioService;
        this.cuentaService = cuentaService;
        this.passwordEncoder = passwordEncoder;
        this.objectMapper = objectMapper;
    }

    /** Valida y devuelve el diff sin escribir absolutamente nada. */
    @Transactional(readOnly = true)
    public ResultadoDeCarga simular(CargaDeTaxonomia carga) {
        Map<String, Long> municipios = validar(carga);
        return procesar(carga, municipios, false);
    }

    /**
     * Aplica la carga completa en una sola transacción: o entra toda o no
     * entra nada. Exige la contraseña del administrador en curso, cotejada con
     * BCrypt antes de tocar la base.
     */
    @Transactional
    public ResultadoDeCarga aplicar(CargaDeTaxonomia carga, String password) {
        Long administradorId = reautenticar(password);
        Map<String, Long> municipios = validar(carga);
        ResultadoDeCarga resultado = procesar(carga, municipios, true);
        taxonomyImportRepository.save(TaxonomyImportEntity.registrar(
                administradorId, carga.version().strip(), comoJson(resultado)));
        return resultado;
    }

    private Long reautenticar(String password) {
        Long id = UsuarioAutenticado.idActual();
        CuentaAutenticable cuenta = id == null
                ? null
                : cuentaService.buscarPorId(id).orElse(null);
        if (cuenta == null
                || cuenta.rol() != RoleName.ADMINISTRADOR
                || !passwordEncoder.matches(password, cuenta.passwordHash())
                || !cuenta.puedeAutenticarse()) {
            throw new ReautenticacionInvalidaException();
        }
        return cuenta.id();
    }

    // ------------------------------------------------------------------
    // Validación: se rechaza el JSON completo con todos los errores y su
    // ruta (universidades[0].facultades[2].codigo), no solo el primero.
    // ------------------------------------------------------------------

    private Map<String, Long> validar(CargaDeTaxonomia carga) {
        List<ValidationError> errores = new ArrayList<>();

        validarTexto(errores, "version", carga.version(), 64);

        List<UniversidadCarga> universidades = carga.universidades();
        if (universidades == null || universidades.isEmpty()) {
            // Una carga vacía desactivaría la taxonomía entera; si esa es la
            // intención real, se hace nodo a nodo, no por un JSON en blanco.
            errores.add(new ValidationError("universidades", "Debe incluir al menos una universidad"));
            throw new CargaInvalidaException(errores);
        }

        if (contarNodos(universidades) > MAXIMO_DE_NODOS) {
            errores.add(new ValidationError(
                    "universidades", "La carga supera el máximo de " + MAXIMO_DE_NODOS + " nodos"));
            throw new CargaInvalidaException(errores);
        }

        Set<String> siglasVistas = new HashSet<>();
        Set<String> codigosDane = new HashSet<>();

        for (int i = 0; i < universidades.size(); i++) {
            UniversidadCarga universidad = universidades.get(i);
            String ruta = "universidades[" + i + "]";
            if (universidad == null) {
                errores.add(new ValidationError(ruta, "Es obligatoria"));
                continue;
            }
            validarTexto(errores, ruta + ".nombre", universidad.nombre(), 255);
            validarTexto(errores, ruta + ".sigla", universidad.sigla(), 32);
            validarTexto(errores, ruta + ".codigoMunicipioDane", universidad.codigoMunicipioDane(), 5);
            if (presente(universidad.sigla()) && !siglasVistas.add(clave(universidad.sigla()))) {
                errores.add(new ValidationError(
                        ruta + ".sigla", "Sigla duplicada: " + universidad.sigla().strip()));
            }
            if (presente(universidad.codigoMunicipioDane())) {
                codigosDane.add(universidad.codigoMunicipioDane().strip());
            }
            validarFacultades(errores, ruta, universidad.facultadesODefecto());
        }

        Map<String, Long> municipios = codigosDane.isEmpty()
                ? Map.of()
                : municipioService.idsPorCodigoDane(codigosDane);

        for (int i = 0; i < universidades.size(); i++) {
            UniversidadCarga universidad = universidades.get(i);
            if (universidad == null || !presente(universidad.codigoMunicipioDane())) {
                continue;
            }
            String codigo = universidad.codigoMunicipioDane().strip();
            if (!municipios.containsKey(codigo)) {
                errores.add(new ValidationError(
                        "universidades[" + i + "].codigoMunicipioDane",
                        "El municipio con código DANE " + codigo + " no existe"));
            }
        }

        if (!errores.isEmpty()) {
            throw new CargaInvalidaException(errores);
        }
        return municipios;
    }

    private void validarFacultades(
            List<ValidationError> errores, String rutaUniversidad, List<FacultadCarga> facultades) {
        Set<String> codigosVistos = new HashSet<>();
        for (int j = 0; j < facultades.size(); j++) {
            FacultadCarga facultad = facultades.get(j);
            String ruta = rutaUniversidad + ".facultades[" + j + "]";
            if (facultad == null) {
                errores.add(new ValidationError(ruta, "Es obligatoria"));
                continue;
            }
            validarTexto(errores, ruta + ".nombre", facultad.nombre(), 255);
            validarTexto(errores, ruta + ".codigo", facultad.codigo(), 32);
            if (presente(facultad.codigo()) && !codigosVistos.add(clave(facultad.codigo()))) {
                errores.add(new ValidationError(
                        ruta + ".codigo", "Código duplicado: " + facultad.codigo().strip()));
            }
            validarAsignaturas(errores, ruta, facultad.asignaturasODefecto());
        }
    }

    private void validarAsignaturas(
            List<ValidationError> errores, String rutaFacultad, List<AsignaturaCarga> asignaturas) {
        Set<String> codigosVistos = new HashSet<>();
        for (int k = 0; k < asignaturas.size(); k++) {
            AsignaturaCarga asignatura = asignaturas.get(k);
            String ruta = rutaFacultad + ".asignaturas[" + k + "]";
            if (asignatura == null) {
                errores.add(new ValidationError(ruta, "Es obligatoria"));
                continue;
            }
            validarTexto(errores, ruta + ".nombre", asignatura.nombre(), 255);
            validarTexto(errores, ruta + ".codigo", asignatura.codigo(), 32);
            if (presente(asignatura.codigo()) && !codigosVistos.add(clave(asignatura.codigo()))) {
                errores.add(new ValidationError(
                        ruta + ".codigo", "Código duplicado: " + asignatura.codigo().strip()));
            }
            validarGrupos(errores, ruta, asignatura.gruposODefecto());
        }
    }

    private void validarGrupos(
            List<ValidationError> errores, String rutaAsignatura, List<GrupoCarga> grupos) {
        if (grupos.isEmpty()) {
            // La jerarquía exige al menos un grupo por asignatura: es el nivel
            // al que se ancla el proyecto.
            errores.add(new ValidationError(rutaAsignatura + ".grupos", "Debe incluir al menos un grupo"));
            return;
        }
        Set<String> clavesVistas = new HashSet<>();
        for (int l = 0; l < grupos.size(); l++) {
            GrupoCarga grupo = grupos.get(l);
            String ruta = rutaAsignatura + ".grupos[" + l + "]";
            if (grupo == null) {
                errores.add(new ValidationError(ruta, "Es obligatorio"));
                continue;
            }
            validarTexto(errores, ruta + ".nombre", grupo.nombre(), 255);
            validarTexto(errores, ruta + ".codigo", grupo.codigo(), 32);
            validarTexto(errores, ruta + ".periodo", grupo.periodo(), 16);
            if (presente(grupo.codigo()) && presente(grupo.periodo())
                    && !clavesVistas.add(clave(grupo.codigo()) + "|" + grupo.periodo().strip())) {
                errores.add(new ValidationError(
                        ruta + ".codigo",
                        "Código y periodo duplicados: " + grupo.codigo().strip()
                                + " " + grupo.periodo().strip()));
            }
        }
    }

    private static void validarTexto(
            List<ValidationError> errores, String ruta, String valor, int maximo) {
        if (!presente(valor)) {
            errores.add(new ValidationError(ruta, "Es obligatorio"));
        } else if (valor.strip().length() > maximo) {
            errores.add(new ValidationError(ruta, "Supera los " + maximo + " caracteres"));
        }
    }

    private static int contarNodos(List<UniversidadCarga> universidades) {
        int total = 0;
        for (UniversidadCarga universidad : universidades) {
            total++;
            if (universidad == null) {
                continue;
            }
            for (FacultadCarga facultad : universidad.facultadesODefecto()) {
                total++;
                if (facultad == null) {
                    continue;
                }
                for (AsignaturaCarga asignatura : facultad.asignaturasODefecto()) {
                    total++;
                    if (asignatura == null) {
                        continue;
                    }
                    total += asignatura.gruposODefecto().size();
                }
            }
        }
        return total;
    }

    // ------------------------------------------------------------------
    // Clasificación y aplicación. La identidad es la clave natural; lo que
    // está en la base y no en el JSON se desactiva en cascada, nunca se borra.
    // ------------------------------------------------------------------

    private ResultadoDeCarga procesar(
            CargaDeTaxonomia carga, Map<String, Long> municipios, boolean aplicar) {

        EstadoActual estado = cargarEstadoActual();
        Acumulador universidades = new Acumulador();
        Acumulador facultades = new Acumulador();
        Acumulador asignaturas = new Acumulador();
        Acumulador grupos = new Acumulador();

        Map<String, UniversityEntity> pendientes = new HashMap<>(estado.universidadesPorSigla);

        for (UniversidadCarga dto : carga.universidades()) {
            UniversityEntity actual = pendientes.remove(clave(dto.sigla()));
            Long municipioId = municipios.get(dto.codigoMunicipioDane().strip());
            String etiqueta = dto.sigla().strip();

            UniversityEntity universidad = actual;
            List<FacultyEntity> facultadesActuales = List.of();
            if (actual == null) {
                universidades.crear(etiqueta);
                if (aplicar) {
                    universidad = universityRepository.save(
                            UniversityEntity.crear(dto.nombre(), dto.sigla(), municipioId));
                }
            } else {
                boolean cambia = !actual.getName().equals(dto.nombre().strip())
                        || !actual.getMunicipalityId().equals(municipioId)
                        || !actual.isActive();
                if (cambia) {
                    universidades.actualizar(etiqueta);
                    if (aplicar) {
                        actual.renombrar(dto.nombre());
                        actual.reubicar(municipioId);
                        actual.activar();
                    }
                } else {
                    universidades.sinCambios();
                }
                facultadesActuales = estado.facultadesDe(actual.getId());
            }
            procesarFacultades(dto, etiqueta, universidad, facultadesActuales,
                    estado, aplicar, facultades, asignaturas, grupos);
        }

        for (UniversityEntity ausente : pendientes.values()) {
            if (ausente.isActive()) {
                universidades.desactivar(ausente.getAcronym());
                if (aplicar) {
                    ausente.desactivar();
                }
            }
            desactivarFacultadesDe(ausente.getId(), ausente.getAcronym(),
                    estado, aplicar, facultades, asignaturas, grupos);
        }

        return new ResultadoDeCarga(
                carga.version().strip(),
                universidades.comoNivel(),
                facultades.comoNivel(),
                asignaturas.comoNivel(),
                grupos.comoNivel());
    }

    private void procesarFacultades(
            UniversidadCarga universidadDto,
            String etiquetaUniversidad,
            UniversityEntity universidad,
            List<FacultyEntity> actuales,
            EstadoActual estado,
            boolean aplicar,
            Acumulador facultades,
            Acumulador asignaturas,
            Acumulador grupos) {

        Map<String, FacultyEntity> pendientes = porClave(actuales, FacultyEntity::getCode);

        for (FacultadCarga dto : universidadDto.facultadesODefecto()) {
            FacultyEntity actual = pendientes.remove(clave(dto.codigo()));
            String etiqueta = etiquetaUniversidad + "/" + dto.codigo().strip();

            FacultyEntity facultad = actual;
            List<SubjectEntity> asignaturasActuales = List.of();
            if (actual == null) {
                facultades.crear(etiqueta);
                if (aplicar) {
                    facultad = facultyRepository.save(
                            FacultyEntity.crear(universidad.getId(), dto.nombre(), dto.codigo()));
                }
            } else {
                boolean cambia = !actual.getName().equals(dto.nombre().strip()) || !actual.isActive();
                if (cambia) {
                    facultades.actualizar(etiqueta);
                    if (aplicar) {
                        actual.renombrar(dto.nombre());
                        actual.activar();
                    }
                } else {
                    facultades.sinCambios();
                }
                asignaturasActuales = estado.asignaturasDe(actual.getId());
            }
            procesarAsignaturas(dto, etiqueta, facultad, asignaturasActuales,
                    estado, aplicar, asignaturas, grupos);
        }

        for (FacultyEntity ausente : pendientes.values()) {
            String etiqueta = etiquetaUniversidad + "/" + ausente.getCode();
            if (ausente.isActive()) {
                facultades.desactivar(etiqueta);
                if (aplicar) {
                    ausente.desactivar();
                }
            }
            desactivarAsignaturasDe(ausente.getId(), etiqueta, estado, aplicar, asignaturas, grupos);
        }
    }

    private void procesarAsignaturas(
            FacultadCarga facultadDto,
            String etiquetaFacultad,
            FacultyEntity facultad,
            List<SubjectEntity> actuales,
            EstadoActual estado,
            boolean aplicar,
            Acumulador asignaturas,
            Acumulador grupos) {

        Map<String, SubjectEntity> pendientes = porClave(actuales, SubjectEntity::getCode);

        for (AsignaturaCarga dto : facultadDto.asignaturasODefecto()) {
            SubjectEntity actual = pendientes.remove(clave(dto.codigo()));
            String etiqueta = etiquetaFacultad + "/" + dto.codigo().strip();

            SubjectEntity asignatura = actual;
            List<AcademicGroupEntity> gruposActuales = List.of();
            if (actual == null) {
                asignaturas.crear(etiqueta);
                if (aplicar) {
                    asignatura = subjectRepository.save(
                            SubjectEntity.crear(facultad.getId(), dto.nombre(), dto.codigo()));
                }
            } else {
                boolean cambia = !actual.getName().equals(dto.nombre().strip()) || !actual.isActive();
                if (cambia) {
                    asignaturas.actualizar(etiqueta);
                    if (aplicar) {
                        actual.renombrar(dto.nombre());
                        actual.activar();
                    }
                } else {
                    asignaturas.sinCambios();
                }
                gruposActuales = estado.gruposDe(actual.getId());
            }
            procesarGrupos(dto, etiqueta, asignatura, gruposActuales, aplicar, grupos);
        }

        for (SubjectEntity ausente : pendientes.values()) {
            String etiqueta = etiquetaFacultad + "/" + ausente.getCode();
            if (ausente.isActive()) {
                asignaturas.desactivar(etiqueta);
                if (aplicar) {
                    ausente.desactivar();
                }
            }
            desactivarGruposDe(ausente.getId(), etiqueta, estado, aplicar, grupos);
        }
    }

    private void procesarGrupos(
            AsignaturaCarga asignaturaDto,
            String etiquetaAsignatura,
            SubjectEntity asignatura,
            List<AcademicGroupEntity> actuales,
            boolean aplicar,
            Acumulador grupos) {

        Map<String, AcademicGroupEntity> pendientes = actuales.stream()
                .collect(Collectors.toMap(
                        grupo -> clave(grupo.getCode()) + "|" + grupo.getTerm(),
                        Function.identity()));

        for (GrupoCarga dto : asignaturaDto.gruposODefecto()) {
            AcademicGroupEntity actual =
                    pendientes.remove(clave(dto.codigo()) + "|" + dto.periodo().strip());
            String etiqueta = etiquetaAsignatura + "/" + dto.codigo().strip()
                    + " " + dto.periodo().strip();

            if (actual == null) {
                grupos.crear(etiqueta);
                if (aplicar) {
                    academicGroupRepository.save(AcademicGroupEntity.crear(
                            asignatura.getId(), dto.nombre(), dto.codigo(), dto.periodo()));
                }
            } else {
                boolean cambia = !actual.getName().equals(dto.nombre().strip()) || !actual.isActive();
                if (cambia) {
                    grupos.actualizar(etiqueta);
                    if (aplicar) {
                        actual.renombrar(dto.nombre());
                        actual.activar();
                    }
                } else {
                    grupos.sinCambios();
                }
            }
        }

        for (AcademicGroupEntity ausente : pendientes.values()) {
            if (ausente.isActive()) {
                grupos.desactivar(etiquetaAsignatura + "/" + ausente.getCode()
                        + " " + ausente.getTerm());
                if (aplicar) {
                    ausente.desactivar();
                }
            }
        }
    }

    private void desactivarFacultadesDe(
            Long universidadId,
            String etiquetaUniversidad,
            EstadoActual estado,
            boolean aplicar,
            Acumulador facultades,
            Acumulador asignaturas,
            Acumulador grupos) {
        for (FacultyEntity facultad : estado.facultadesDe(universidadId)) {
            String etiqueta = etiquetaUniversidad + "/" + facultad.getCode();
            if (facultad.isActive()) {
                facultades.desactivar(etiqueta);
                if (aplicar) {
                    facultad.desactivar();
                }
            }
            desactivarAsignaturasDe(facultad.getId(), etiqueta, estado, aplicar, asignaturas, grupos);
        }
    }

    private void desactivarAsignaturasDe(
            Long facultadId,
            String etiquetaFacultad,
            EstadoActual estado,
            boolean aplicar,
            Acumulador asignaturas,
            Acumulador grupos) {
        for (SubjectEntity asignatura : estado.asignaturasDe(facultadId)) {
            String etiqueta = etiquetaFacultad + "/" + asignatura.getCode();
            if (asignatura.isActive()) {
                asignaturas.desactivar(etiqueta);
                if (aplicar) {
                    asignatura.desactivar();
                }
            }
            desactivarGruposDe(asignatura.getId(), etiqueta, estado, aplicar, grupos);
        }
    }

    private void desactivarGruposDe(
            Long asignaturaId,
            String etiquetaAsignatura,
            EstadoActual estado,
            boolean aplicar,
            Acumulador grupos) {
        for (AcademicGroupEntity grupo : estado.gruposDe(asignaturaId)) {
            if (grupo.isActive()) {
                grupos.desactivar(etiquetaAsignatura + "/" + grupo.getCode() + " " + grupo.getTerm());
                if (aplicar) {
                    grupo.desactivar();
                }
            }
        }
    }

    private EstadoActual cargarEstadoActual() {
        Map<String, UniversityEntity> universidadesPorSigla = porClave(
                universityRepository.findAll(), UniversityEntity::getAcronym);
        Map<Long, List<FacultyEntity>> facultadesPorUniversidad = facultyRepository.findAll().stream()
                .collect(Collectors.groupingBy(FacultyEntity::getUniversityId));
        Map<Long, List<SubjectEntity>> asignaturasPorFacultad = subjectRepository.findAll().stream()
                .collect(Collectors.groupingBy(SubjectEntity::getFacultyId));
        Map<Long, List<AcademicGroupEntity>> gruposPorAsignatura =
                academicGroupRepository.findAll().stream()
                        .collect(Collectors.groupingBy(AcademicGroupEntity::getSubjectId));
        return new EstadoActual(
                universidadesPorSigla, facultadesPorUniversidad,
                asignaturasPorFacultad, gruposPorAsignatura);
    }

    private static <T> Map<String, T> porClave(List<T> elementos, Function<T, String> codigo) {
        return elementos.stream()
                .collect(Collectors.toMap(elemento -> clave(codigo.apply(elemento)), Function.identity()));
    }

    /** Las claves naturales se comparan sin distinguir mayúsculas. */
    private static String clave(String valor) {
        return valor.strip().toUpperCase(Locale.ROOT);
    }

    private static boolean presente(String valor) {
        return valor != null && !valor.isBlank();
    }

    private String comoJson(ResultadoDeCarga resultado) {
        try {
            return objectMapper.writeValueAsString(resultado);
        } catch (JsonProcessingException imposible) {
            throw new IllegalStateException("El resumen de la carga no se pudo serializar", imposible);
        }
    }

    private record EstadoActual(
            Map<String, UniversityEntity> universidadesPorSigla,
            Map<Long, List<FacultyEntity>> facultadesPorUniversidad,
            Map<Long, List<SubjectEntity>> asignaturasPorFacultad,
            Map<Long, List<AcademicGroupEntity>> gruposPorAsignatura) {

        List<FacultyEntity> facultadesDe(Long universidadId) {
            return facultadesPorUniversidad.getOrDefault(universidadId, List.of());
        }

        List<SubjectEntity> asignaturasDe(Long facultadId) {
            return asignaturasPorFacultad.getOrDefault(facultadId, List.of());
        }

        List<AcademicGroupEntity> gruposDe(Long asignaturaId) {
            return gruposPorAsignatura.getOrDefault(asignaturaId, List.of());
        }
    }

    private static final class Acumulador {

        private final List<String> creadas = new ArrayList<>();
        private final List<String> actualizadas = new ArrayList<>();
        private final List<String> desactivadas = new ArrayList<>();
        private int sinCambios;

        void crear(String etiqueta) {
            creadas.add(etiqueta);
        }

        void actualizar(String etiqueta) {
            actualizadas.add(etiqueta);
        }

        void desactivar(String etiqueta) {
            desactivadas.add(etiqueta);
        }

        void sinCambios() {
            sinCambios++;
        }

        NivelDeCarga comoNivel() {
            return NivelDeCarga.de(creadas, actualizadas, desactivadas, sinCambios);
        }
    }
}
