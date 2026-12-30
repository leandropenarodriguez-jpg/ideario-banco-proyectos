package com.ideario.banco.taxonomy.service;

import com.ideario.banco.shared.error.ResourceNotFoundException;
import com.ideario.banco.taxonomy.api.ArbolDeTaxonomia;
import com.ideario.banco.taxonomy.api.ArbolDeTaxonomia.AsignaturaDelArbol;
import com.ideario.banco.taxonomy.api.ArbolDeTaxonomia.FacultadDelArbol;
import com.ideario.banco.taxonomy.api.ArbolDeTaxonomia.GrupoDelArbol;
import com.ideario.banco.taxonomy.api.ArbolDeTaxonomia.UniversidadDelArbol;
import com.ideario.banco.taxonomy.domain.AcademicGroupEntity;
import com.ideario.banco.taxonomy.domain.FacultyEntity;
import com.ideario.banco.taxonomy.domain.SubjectEntity;
import com.ideario.banco.taxonomy.domain.UniversityEntity;
import com.ideario.banco.taxonomy.repository.AcademicGroupRepository;
import com.ideario.banco.taxonomy.repository.ArbolDeTaxonomiaRepository;
import com.ideario.banco.taxonomy.repository.ArbolDeTaxonomiaRepository.FilaDelArbol;
import com.ideario.banco.taxonomy.repository.FacultyRepository;
import com.ideario.banco.taxonomy.repository.SubjectRepository;
import com.ideario.banco.taxonomy.repository.UniversityRepository;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Lecturas de la taxonomía: niveles paginados y árbol completo. */
@Service
public class ConsultaDeTaxonomiaService {

    private final UniversityRepository universityRepository;
    private final FacultyRepository facultyRepository;
    private final SubjectRepository subjectRepository;
    private final AcademicGroupRepository academicGroupRepository;
    private final ArbolDeTaxonomiaRepository arbolDeTaxonomiaRepository;

    public ConsultaDeTaxonomiaService(
            UniversityRepository universityRepository,
            FacultyRepository facultyRepository,
            SubjectRepository subjectRepository,
            AcademicGroupRepository academicGroupRepository,
            ArbolDeTaxonomiaRepository arbolDeTaxonomiaRepository) {
        this.universityRepository = universityRepository;
        this.facultyRepository = facultyRepository;
        this.subjectRepository = subjectRepository;
        this.academicGroupRepository = academicGroupRepository;
        this.arbolDeTaxonomiaRepository = arbolDeTaxonomiaRepository;
    }

    @Transactional(readOnly = true)
    public Page<UniversityEntity> universidades(boolean incluirInactivos, Pageable paginacion) {
        return incluirInactivos
                ? universityRepository.findAll(paginacion)
                : universityRepository.findByActiveTrue(paginacion);
    }

    @Transactional(readOnly = true)
    public Page<FacultyEntity> facultadesDe(
            Long universidadId, boolean incluirInactivos, Pageable paginacion) {
        if (!universityRepository.existsById(universidadId)) {
            throw new ResourceNotFoundException("La universidad no existe");
        }
        return incluirInactivos
                ? facultyRepository.findByUniversityId(universidadId, paginacion)
                : facultyRepository.findByUniversityIdAndActiveTrue(universidadId, paginacion);
    }

    @Transactional(readOnly = true)
    public Page<SubjectEntity> asignaturasDe(
            Long facultadId, boolean incluirInactivos, Pageable paginacion) {
        if (!facultyRepository.existsById(facultadId)) {
            throw new ResourceNotFoundException("La facultad no existe");
        }
        return incluirInactivos
                ? subjectRepository.findByFacultyId(facultadId, paginacion)
                : subjectRepository.findByFacultyIdAndActiveTrue(facultadId, paginacion);
    }

    @Transactional(readOnly = true)
    public Page<AcademicGroupEntity> gruposDe(
            Long asignaturaId, boolean incluirInactivos, Pageable paginacion) {
        if (!subjectRepository.existsById(asignaturaId)) {
            throw new ResourceNotFoundException("La asignatura no existe");
        }
        return incluirInactivos
                ? academicGroupRepository.findBySubjectId(asignaturaId, paginacion)
                : academicGroupRepository.findBySubjectIdAndActiveTrue(asignaturaId, paginacion);
    }

    /**
     * Puerta para otros módulos: si el grupo y toda su procedencia admiten proyectos.
     *
     * <p>Devuelve un booleano y no la entidad porque {@code AcademicGroupEntity}
     * no sale de este módulo (AGENTS.md §3). Vacío significa que el grupo no
     * existe, y es distinto de existir desactivado: quien pregunta necesita
     * poder decir cuál de los dos casos rechaza.
     */
    @Transactional(readOnly = true)
    public java.util.Optional<Boolean> grupoAdmiteProyectos(Long grupoId) {
        return academicGroupRepository.admiteProyectosEnCadena(grupoId);
    }

    /**
     * Facultad a la que pertenece un grupo, subiendo por su asignatura.
     *
     * <p>La usa el análisis para resolver el modo, que se puede anular por
     * facultad. Cruza como identificador, nunca como entidad.
     */
    @Transactional(readOnly = true)
    public java.util.Optional<Long> facultadDelGrupo(Long grupoId) {
        if (grupoId == null) {
            return java.util.Optional.empty();
        }
        return academicGroupRepository.findById(grupoId)
                .map(AcademicGroupEntity::getSubjectId)
                .flatMap(subjectRepository::findById)
                .map(SubjectEntity::getFacultyId);
    }

    /** Árbol completo a partir de una sola consulta; el armado es en memoria. */
    @Transactional(readOnly = true)
    public ArbolDeTaxonomia arbol(boolean incluirInactivos) {
        Map<Long, UniversidadEnArmado> universidades = new LinkedHashMap<>();

        for (FilaDelArbol fila : arbolDeTaxonomiaRepository.filas(!incluirInactivos)) {
            UniversidadEnArmado universidad = universidades.computeIfAbsent(
                    fila.universidadId(), id -> new UniversidadEnArmado(fila));
            if (fila.facultadId() == null) {
                continue;
            }
            FacultadEnArmado facultad = universidad.facultades.computeIfAbsent(
                    fila.facultadId(), id -> new FacultadEnArmado(fila));
            if (fila.asignaturaId() == null) {
                continue;
            }
            AsignaturaEnArmado asignatura = facultad.asignaturas.computeIfAbsent(
                    fila.asignaturaId(), id -> new AsignaturaEnArmado(fila));
            if (fila.grupoId() == null) {
                continue;
            }
            asignatura.grupos.add(new GrupoDelArbol(
                    fila.grupoId(), fila.grupoNombre(), fila.grupoCodigo(),
                    fila.grupoPeriodo(), Boolean.TRUE.equals(fila.grupoActivo()),
                    fila.grupoProyectos()));
        }

        return new ArbolDeTaxonomia(
                universidades.values().stream().map(UniversidadEnArmado::comoDto).toList());
    }

    private static final class UniversidadEnArmado {

        private final FilaDelArbol fila;
        private final Map<Long, FacultadEnArmado> facultades = new LinkedHashMap<>();

        private UniversidadEnArmado(FilaDelArbol fila) {
            this.fila = fila;
        }

        private UniversidadDelArbol comoDto() {
            return new UniversidadDelArbol(
                    fila.universidadId(), fila.universidadNombre(), fila.universidadSigla(),
                    fila.universidadActiva(),
                    facultades.values().stream().map(FacultadEnArmado::comoDto).toList());
        }
    }

    private static final class FacultadEnArmado {

        private final FilaDelArbol fila;
        private final Map<Long, AsignaturaEnArmado> asignaturas = new LinkedHashMap<>();

        private FacultadEnArmado(FilaDelArbol fila) {
            this.fila = fila;
        }

        private FacultadDelArbol comoDto() {
            return new FacultadDelArbol(
                    fila.facultadId(), fila.facultadNombre(), fila.facultadCodigo(),
                    Boolean.TRUE.equals(fila.facultadActiva()),
                    asignaturas.values().stream().map(AsignaturaEnArmado::comoDto).toList());
        }
    }

    private static final class AsignaturaEnArmado {

        private final FilaDelArbol fila;
        private final List<GrupoDelArbol> grupos = new ArrayList<>();

        private AsignaturaEnArmado(FilaDelArbol fila) {
            this.fila = fila;
        }

        private AsignaturaDelArbol comoDto() {
            return new AsignaturaDelArbol(
                    fila.asignaturaId(), fila.asignaturaNombre(), fila.asignaturaCodigo(),
                    Boolean.TRUE.equals(fila.asignaturaActiva()),
                    List.copyOf(grupos));
        }
    }
}
