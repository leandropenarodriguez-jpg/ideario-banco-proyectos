package com.ideario.banco.taxonomy.service;

import com.ideario.banco.geo.service.MunicipioService;
import com.ideario.banco.shared.error.BusinessRuleViolationException;
import com.ideario.banco.shared.error.ResourceNotFoundException;
import com.ideario.banco.taxonomy.domain.AcademicGroupEntity;
import com.ideario.banco.taxonomy.domain.FacultyEntity;
import com.ideario.banco.taxonomy.domain.NivelDeTaxonomia;
import com.ideario.banco.taxonomy.domain.SubjectEntity;
import com.ideario.banco.taxonomy.domain.UniversityEntity;
import com.ideario.banco.taxonomy.repository.AcademicGroupRepository;
import com.ideario.banco.taxonomy.repository.FacultyRepository;
import com.ideario.banco.taxonomy.repository.SubjectRepository;
import com.ideario.banco.taxonomy.repository.UniversityRepository;
import java.util.Set;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Edición manual de la taxonomía, alternativa a la carga masiva por JSON.
 *
 * Cada alta comprueba que el padre existe y está activo: colgar una asignatura
 * de una facultad desactivada crearía una rama inalcanzable desde el árbol.
 * Nada se borra — el cambio de estado es la única baja (RN-007).
 */
@Service
public class EdicionDeTaxonomiaService {

    private final UniversityRepository universityRepository;
    private final FacultyRepository facultyRepository;
    private final SubjectRepository subjectRepository;
    private final AcademicGroupRepository academicGroupRepository;
    private final MunicipioService municipioService;

    public EdicionDeTaxonomiaService(
            UniversityRepository universityRepository,
            FacultyRepository facultyRepository,
            SubjectRepository subjectRepository,
            AcademicGroupRepository academicGroupRepository,
            MunicipioService municipioService) {
        this.universityRepository = universityRepository;
        this.facultyRepository = facultyRepository;
        this.subjectRepository = subjectRepository;
        this.academicGroupRepository = academicGroupRepository;
        this.municipioService = municipioService;
    }

    @Transactional
    public Long crearUniversidad(String nombre, String sigla, String codigoMunicipioDane) {
        Long municipioId = municipioService.idsPorCodigoDane(Set.of(codigoMunicipioDane))
                .get(codigoMunicipioDane);
        if (municipioId == null) {
            throw new BusinessRuleViolationException(
                    "El municipio con código DANE " + codigoMunicipioDane + " no existe");
        }
        return guardar(() -> universityRepository
                .save(UniversityEntity.crear(nombre, sigla, municipioId)).getId(),
                "Ya existe una universidad con esa sigla");
    }

    @Transactional
    public Long crearFacultad(Long universidadId, String nombre, String codigo) {
        exigirUniversidadActiva(universidadId);
        return guardar(() -> facultyRepository
                .save(FacultyEntity.crear(universidadId, nombre, codigo)).getId(),
                "Ya existe una facultad con ese código en la universidad");
    }

    @Transactional
    public Long crearAsignatura(Long facultadId, String nombre, String codigo) {
        exigirFacultadActiva(facultadId);
        return guardar(() -> subjectRepository
                .save(SubjectEntity.crear(facultadId, nombre, codigo)).getId(),
                "Ya existe una asignatura con ese código en la facultad");
    }

    @Transactional
    public Long crearGrupo(Long asignaturaId, String nombre, String codigo, String periodo) {
        exigirAsignaturaActiva(asignaturaId);
        return guardar(() -> academicGroupRepository
                .save(AcademicGroupEntity.crear(asignaturaId, nombre, codigo, periodo)).getId(),
                "Ya existe un grupo con ese código para la asignatura en ese periodo");
    }

    @Transactional
    public void renombrar(NivelDeTaxonomia nivel, Long id, String nombre) {
        switch (nivel) {
            case UNIVERSIDAD -> universidad(id).renombrar(nombre);
            case FACULTAD -> facultad(id).renombrar(nombre);
            case ASIGNATURA -> asignatura(id).renombrar(nombre);
            case GRUPO -> grupo(id).renombrar(nombre);
        }
    }

    /**
     * Desactivar un nivel no toca a sus descendientes: quedan inalcanzables
     * desde el árbol activo, pero conservan su propio estado para que
     * reactivar el padre restituya la rama tal como estaba.
     */
    @Transactional
    public void cambiarEstado(NivelDeTaxonomia nivel, Long id, boolean activa) {
        switch (nivel) {
            case UNIVERSIDAD -> {
                UniversityEntity universidad = universidad(id);
                if (activa) {
                    universidad.activar();
                } else {
                    universidad.desactivar();
                }
            }
            case FACULTAD -> {
                FacultyEntity facultad = facultad(id);
                if (activa) {
                    facultad.activar();
                } else {
                    facultad.desactivar();
                }
            }
            case ASIGNATURA -> {
                SubjectEntity asignatura = asignatura(id);
                if (activa) {
                    asignatura.activar();
                } else {
                    asignatura.desactivar();
                }
            }
            case GRUPO -> {
                AcademicGroupEntity grupo = grupo(id);
                if (activa) {
                    grupo.activar();
                } else {
                    grupo.desactivar();
                }
            }
        }
    }

    /**
     * Traduce el choque contra un índice único a un conflicto de negocio con
     * mensaje comprensible: el cliente no debe recibir el detalle del índice.
     */
    private static Long guardar(java.util.function.Supplier<Long> alta, String mensajeDeConflicto) {
        try {
            return alta.get();
        } catch (DataIntegrityViolationException excepcion) {
            throw new BusinessRuleViolationException(mensajeDeConflicto);
        }
    }

    private void exigirUniversidadActiva(Long id) {
        if (!universidad(id).isActive()) {
            throw new BusinessRuleViolationException(
                    "No se puede agregar una facultad a una universidad desactivada");
        }
    }

    private void exigirFacultadActiva(Long id) {
        if (!facultad(id).isActive()) {
            throw new BusinessRuleViolationException(
                    "No se puede agregar una asignatura a una facultad desactivada");
        }
    }

    private void exigirAsignaturaActiva(Long id) {
        if (!asignatura(id).isActive()) {
            throw new BusinessRuleViolationException(
                    "No se puede agregar un grupo a una asignatura desactivada");
        }
    }

    private UniversityEntity universidad(Long id) {
        return universityRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("La universidad no existe"));
    }

    private FacultyEntity facultad(Long id) {
        return facultyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("La facultad no existe"));
    }

    private SubjectEntity asignatura(Long id) {
        return subjectRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("La asignatura no existe"));
    }

    private AcademicGroupEntity grupo(Long id) {
        return academicGroupRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("El grupo no existe"));
    }
}
