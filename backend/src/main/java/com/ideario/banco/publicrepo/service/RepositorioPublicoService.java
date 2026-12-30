package com.ideario.banco.publicrepo.service;

import com.ideario.banco.attachment.service.AdjuntoDescargable;
import com.ideario.banco.attachment.service.AdjuntoService;
import com.ideario.banco.publicrepo.repository.FiltroPublico;
import com.ideario.banco.publicrepo.repository.OrdenPublico;
import com.ideario.banco.publicrepo.repository.ProyeccionPublica;
import com.ideario.banco.publicrepo.repository.RepositorioPublicoRepository;
import com.ideario.banco.shared.error.ResourceNotFoundException;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cara pública del banco de proyectos (RF-022, RF-023).
 *
 * <p>Todo lo que sale de aquí lo puede leer cualquiera, así que no hay ninguna
 * comprobación de identidad: la única barrera es <em>qué</em> se consulta, y esa
 * vive en la consulta del repositorio.
 */
@Service
public class RepositorioPublicoService {

    private final RepositorioPublicoRepository repositorio;
    private final AdjuntoService adjuntoService;

    public RepositorioPublicoService(
            RepositorioPublicoRepository repositorio, AdjuntoService adjuntoService) {
        this.repositorio = repositorio;
        this.adjuntoService = adjuntoService;
    }

    @Transactional(readOnly = true)
    public Page<ProyeccionPublica.Fila> listar(
            FiltroPublico filtro, OrdenPublico orden, Pageable paginacion) {

        List<ProyeccionPublica.Fila> filas = repositorio.listar(
                filtro, orden, paginacion.getPageSize(), paginacion.getOffset());

        // Los ODS validados se piden en bloque para la página entera: pedirlos
        // por proyecto serían tantas consultas como filas.
        var porCodigo = repositorio.odsPorCodigo(
                filas.stream().map(ProyeccionPublica.Fila::codigo).toList());
        List<ProyeccionPublica.Fila> conOds = filas.stream()
                .map(fila -> fila.conOds(porCodigo.getOrDefault(fila.codigo(), List.of())))
                .toList();

        return new PageImpl<>(conOds, paginacion, repositorio.total(filtro));
    }

    /**
     * Opciones de los filtros, sacadas de lo que de verdad hay publicado.
     *
     * <p>No se reutiliza el catálogo de administración, que exige sesión y sirve
     * para otra cosa: aquel administra el catálogo entero y este solo lista lo
     * que un visitante puede llegar a encontrar.
     */
    @Transactional(readOnly = true)
    public Map<String, List<ProyeccionPublica.Opcion>> filtros() {
        return Map.of(
                "categorias", repositorio.opcionesDe("categoria"),
                "tipos", repositorio.opcionesDe("tipo"),
                "anos", repositorio.opcionesDe("ano"),
                "departamentos", repositorio.opcionesDe("departamento"),
                "municipios", repositorio.opcionesDe("municipio"),
                "facultades", repositorio.opcionesDe("facultad"),
                "universidades", repositorio.opcionesDe("universidad"));
    }

    /**
     * Un código que no corresponde a nada publicable no existe para quien pregunta.
     *
     * <p>Los ODS validados se piden aparte y con la misma consulta que el listado:
     * la ficha y la tarjeta del mismo proyecto tienen que decir lo mismo, y unir
     * los objetivos en la consulta de la ficha la multiplicaría por cada uno.
     */
    @Transactional(readOnly = true)
    public ProyeccionPublica.Ficha porCodigo(String codigo) {
        ProyeccionPublica.Ficha ficha = repositorio.porCodigo(codigo)
                .orElseThrow(() -> new ResourceNotFoundException("El proyecto no existe"));
        return ficha.conOds(
                repositorio.odsPorCodigo(List.of(codigo)).getOrDefault(codigo, List.of()));
    }

    /**
     * Descarga anónima. La autorización es la propia consulta: si el adjunto no
     * es público, está eliminado o su proyecto ya no se publica, aquí no llega.
     */
    @Transactional(readOnly = true)
    public AdjuntoDescargable descargar(long adjuntoId) {
        if (!repositorio.esDescargablePorCualquiera(adjuntoId)) {
            throw new ResourceNotFoundException("El documento no existe");
        }
        return adjuntoService.descargarSinComprobarPropiedad(adjuntoId);
    }
}
