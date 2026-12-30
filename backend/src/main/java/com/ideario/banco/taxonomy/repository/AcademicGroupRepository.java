package com.ideario.banco.taxonomy.repository;

import com.ideario.banco.taxonomy.domain.AcademicGroupEntity;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AcademicGroupRepository extends JpaRepository<AcademicGroupEntity, Long> {

    Page<AcademicGroupEntity> findBySubjectId(Long subjectId, Pageable pageable);

    Page<AcademicGroupEntity> findBySubjectIdAndActiveTrue(Long subjectId, Pageable pageable);

    /** Un grupo solo admite proyectos si toda su procedencia sigue habilitada. */
    @Query(value = """
            SELECT grupo.active AND asignatura.active AND facultad.active AND universidad.active
            FROM academic_groups grupo
            JOIN subjects asignatura ON asignatura.id = grupo.subject_id
            JOIN faculties facultad ON facultad.id = asignatura.faculty_id
            JOIN universities universidad ON universidad.id = facultad.university_id
            WHERE grupo.id = :grupoId
            """, nativeQuery = true)
    Optional<Boolean> admiteProyectosEnCadena(@Param("grupoId") Long grupoId);
}
