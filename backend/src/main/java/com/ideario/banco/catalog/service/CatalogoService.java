package com.ideario.banco.catalog.service;

import com.ideario.banco.catalog.domain.CategoryEntity;
import com.ideario.banco.catalog.domain.ProjectTypeEntity;
import com.ideario.banco.catalog.repository.CategoryRepository;
import com.ideario.banco.catalog.repository.ProjectTypeRepository;
import com.ideario.banco.shared.error.BusinessRuleViolationException;
import com.ideario.banco.shared.error.ResourceNotFoundException;
import java.util.function.Supplier;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Catálogos de categorías y tipos de proyecto (RF-012).
 *
 * <p>Nada se borra: la baja es la desactivación (RN-007). Los proyectos ya
 * clasificados siguen apuntando a la fila, así que borrarla dejaría huérfano
 * el historial.
 */
@Service
public class CatalogoService {

    private final CategoryRepository categoryRepository;
    private final ProjectTypeRepository projectTypeRepository;

    public CatalogoService(
            CategoryRepository categoryRepository, ProjectTypeRepository projectTypeRepository) {
        this.categoryRepository = categoryRepository;
        this.projectTypeRepository = projectTypeRepository;
    }

    @Transactional(readOnly = true)
    public Page<CategoryEntity> categorias(boolean incluirInactivos, Pageable paginacion) {
        return incluirInactivos
                ? categoryRepository.findAll(paginacion)
                : categoryRepository.findByActiveTrue(paginacion);
    }

    @Transactional(readOnly = true)
    public Page<ProjectTypeEntity> tiposDeProyecto(boolean incluirInactivos, Pageable paginacion) {
        return incluirInactivos
                ? projectTypeRepository.findAll(paginacion)
                : projectTypeRepository.findByActiveTrue(paginacion);
    }

    @Transactional
    public CategoryEntity crearCategoria(String nombre, String clave) {
        return guardar(
                () -> categoryRepository.save(CategoryEntity.crear(nombre, clave)),
                "Ya existe una categoría con ese nombre o esa clave");
    }

    @Transactional
    public ProjectTypeEntity crearTipo(String nombre) {
        return guardar(
                () -> projectTypeRepository.save(ProjectTypeEntity.crear(nombre)),
                "Ya existe un tipo de proyecto con ese nombre");
    }

    /** El nombre cambia; la clave no, porque es la identidad de la categoría. */
    @Transactional
    public CategoryEntity renombrarCategoria(Long id, String nombre) {
        CategoryEntity categoria = categoria(id);
        guardar(() -> {
            categoria.renombrar(nombre);
            return categoryRepository.saveAndFlush(categoria);
        }, "Ya existe una categoría con ese nombre");
        return categoria;
    }

    @Transactional
    public ProjectTypeEntity renombrarTipo(Long id, String nombre) {
        ProjectTypeEntity tipo = tipo(id);
        guardar(() -> {
            tipo.renombrar(nombre);
            return projectTypeRepository.saveAndFlush(tipo);
        }, "Ya existe un tipo de proyecto con ese nombre");
        return tipo;
    }

    @Transactional
    public CategoryEntity cambiarEstadoDeCategoria(Long id, boolean activa) {
        CategoryEntity categoria = categoria(id);
        if (activa) {
            categoria.activar();
        } else {
            categoria.desactivar();
        }
        return categoria;
    }

    @Transactional
    public ProjectTypeEntity cambiarEstadoDeTipo(Long id, boolean activo) {
        ProjectTypeEntity tipo = tipo(id);
        if (activo) {
            tipo.activar();
        } else {
            tipo.desactivar();
        }
        return tipo;
    }

    private CategoryEntity categoria(Long id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("La categoría no existe"));
    }

    private ProjectTypeEntity tipo(Long id) {
        return projectTypeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("El tipo de proyecto no existe"));
    }

    /** El choque contra un índice único es un conflicto de negocio, no un 500. */
    private static <T> T guardar(Supplier<T> operacion, String mensajeDeConflicto) {
        try {
            return operacion.get();
        } catch (DataIntegrityViolationException duplicado) {
            throw new BusinessRuleViolationException(mensajeDeConflicto);
        }
    }
}
