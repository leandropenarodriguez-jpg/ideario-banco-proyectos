package com.ideario.banco.taxonomy.api;

import com.ideario.banco.shared.error.ResourceNotFoundException;
import com.ideario.banco.taxonomy.api.SolicitudesDeEdicion.CambioDeEstado;
import com.ideario.banco.taxonomy.api.SolicitudesDeEdicion.CambioDeNombre;
import com.ideario.banco.taxonomy.api.SolicitudesDeEdicion.NuevaUniversidad;
import com.ideario.banco.taxonomy.api.SolicitudesDeEdicion.NuevoGrupo;
import com.ideario.banco.taxonomy.api.SolicitudesDeEdicion.NuevoNodoConCodigo;
import com.ideario.banco.taxonomy.domain.NivelDeTaxonomia;
import com.ideario.banco.taxonomy.service.EdicionDeTaxonomiaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Edición manual de la taxonomía. Complementa la carga masiva por JSON para
 * los ajustes puntuales que no justifican regenerar el archivo oficial.
 *
 * Todo el controlador es exclusivo del administrador. A diferencia de la carga
 * masiva no exige reautenticación: el alcance de una operación puntual es un
 * solo nodo, no la estructura completa.
 */
@Tag(name = "Taxonomía académica · edición")
@RestController
@RequestMapping("/api/v1/taxonomia")
@PreAuthorize("hasRole('ADMINISTRADOR')")
public class EdicionDeTaxonomiaController {

    private final EdicionDeTaxonomiaService edicionDeTaxonomiaService;

    public EdicionDeTaxonomiaController(EdicionDeTaxonomiaService edicionDeTaxonomiaService) {
        this.edicionDeTaxonomiaService = edicionDeTaxonomiaService;
    }

    @Operation(summary = "Crea una universidad. Solo administrador.")
    @PostMapping("/universidades")
    public ResponseEntity<Void> crearUniversidad(@Valid @RequestBody NuevaUniversidad solicitud) {
        Long id = edicionDeTaxonomiaService.crearUniversidad(
                solicitud.nombre(), solicitud.sigla(), solicitud.codigoMunicipioDane());
        return creado("/api/v1/taxonomia/universidades/" + id);
    }

    @Operation(summary = "Crea una facultad en una universidad. Solo administrador.")
    @PostMapping("/universidades/{id}/facultades")
    public ResponseEntity<Void> crearFacultad(
            @PathVariable Long id, @Valid @RequestBody NuevoNodoConCodigo solicitud) {
        Long creado = edicionDeTaxonomiaService.crearFacultad(
                id, solicitud.nombre(), solicitud.codigo());
        return creado("/api/v1/taxonomia/facultades/" + creado);
    }

    @Operation(summary = "Crea una asignatura en una facultad. Solo administrador.")
    @PostMapping("/facultades/{id}/asignaturas")
    public ResponseEntity<Void> crearAsignatura(
            @PathVariable Long id, @Valid @RequestBody NuevoNodoConCodigo solicitud) {
        Long creado = edicionDeTaxonomiaService.crearAsignatura(
                id, solicitud.nombre(), solicitud.codigo());
        return creado("/api/v1/taxonomia/asignaturas/" + creado);
    }

    @Operation(summary = "Crea un grupo en una asignatura. Solo administrador.")
    @PostMapping("/asignaturas/{id}/grupos")
    public ResponseEntity<Void> crearGrupo(
            @PathVariable Long id, @Valid @RequestBody NuevoGrupo solicitud) {
        Long creado = edicionDeTaxonomiaService.crearGrupo(
                id, solicitud.nombre(), solicitud.codigo(), solicitud.periodo());
        return creado("/api/v1/taxonomia/grupos/" + creado);
    }

    @Operation(summary = "Renombra un nodo de cualquier nivel. Solo administrador.")
    @PatchMapping("/{nivel}/{id}")
    public ResponseEntity<Void> renombrar(
            @PathVariable String nivel,
            @PathVariable Long id,
            @Valid @RequestBody CambioDeNombre solicitud) {
        edicionDeTaxonomiaService.renombrar(nivelDeRuta(nivel), id, solicitud.nombre());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Activa o desactiva un nodo. Nunca se borra. Solo administrador.")
    @PatchMapping("/{nivel}/{id}/estado")
    public ResponseEntity<Void> cambiarEstado(
            @PathVariable String nivel,
            @PathVariable Long id,
            @Valid @RequestBody CambioDeEstado solicitud) {
        edicionDeTaxonomiaService.cambiarEstado(nivelDeRuta(nivel), id, solicitud.activa());
        return ResponseEntity.noContent().build();
    }

    /** Un segmento que no nombra un nivel es una ruta inexistente, no un 400. */
    private static NivelDeTaxonomia nivelDeRuta(String segmento) {
        try {
            return NivelDeTaxonomia.desdeSegmento(segmento);
        } catch (IllegalArgumentException excepcion) {
            throw new ResourceNotFoundException("La ruta solicitada no existe");
        }
    }

    private static ResponseEntity<Void> creado(String ubicacion) {
        return ResponseEntity.created(URI.create(ubicacion)).build();
    }
}
