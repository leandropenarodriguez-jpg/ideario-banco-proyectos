package com.ideario.banco.project.repository;

import com.ideario.banco.project.domain.ProjectEntity;
import com.ideario.banco.project.domain.ProjectStatus;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProjectRepository
        extends JpaRepository<ProjectEntity, Long>, JpaSpecificationExecutor<ProjectEntity> {

    /**
     * RN-003. La propiedad se comprueba <em>en la consulta</em>, no filtrando en
     * memoria después de traer la fila: así el caso "existe pero es de otro" y
     * el caso "no existe" son indistinguibles desde fuera y el 404 no se puede
     * usar para enumerar la base.
     */
    Optional<ProjectEntity> findByIdAndOwnerId(Long id, Long ownerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT proyecto FROM ProjectEntity proyecto WHERE proyecto.id = :id")
    Optional<ProjectEntity> bloquearPorId(@Param("id") Long id);

    /**
     * Cerrojo común de las escrituras del autor. Estado y declaración ODS
     * comparten esta fila, de modo que ninguno puede validar sobre una versión
     * del estado y escribir después de que la otra operación lo haya movido.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT proyecto FROM ProjectEntity proyecto
            WHERE proyecto.id = :id AND proyecto.ownerId = :ownerId
            """)
    Optional<ProjectEntity> bloquearPropio(
            @Param("id") Long id, @Param("ownerId") Long ownerId);

    /**
     * RN-012: cuántas propuestas del autor esperan decisión. Se cuenta en la
     * base y no trayendo sus proyectos a memoria: el tope se comprueba en cada
     * envío y un autor con historial largo haría de esa comprobación el punto
     * más caro del flujo.
     */
    long countByOwnerIdAndStatusIn(Long ownerId, Collection<ProjectStatus> estados);

    /** Conteo del cupo de borradores, resuelto por dueño dentro de PostgreSQL. */
    long countByOwnerIdAndStatus(Long ownerId, ProjectStatus estado);

    boolean existsByCode(String code);

    /**
     * Consecutivo del código de proyecto. Nativa a propósito: JPA no expone las
     * secuencias de PostgreSQL y calcularlo con `MAX(code)` tendría condición de
     * carrera (V6).
     */
    @Query(value = "SELECT nextval('project_code_seq')", nativeQuery = true)
    long siguienteConsecutivoDeCodigo();
}
