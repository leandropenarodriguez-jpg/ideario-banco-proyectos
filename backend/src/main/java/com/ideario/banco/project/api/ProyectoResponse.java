package com.ideario.banco.project.api;

import com.ideario.banco.project.domain.ProjectEntity;
import java.time.Instant;
import java.util.List;

/** Detalle del proyecto. El hash de nada sale de aquí: solo la ficha y su estado. */
public record ProyectoResponse(
        Long id,
        String codigo,
        String titulo,
        String estado,
        Long categoriaId,
        Long tipoId,
        Long municipioId,
        Long grupoId,
        Long tutorId,
        String tutorNombre,
        String resumen,
        String planteamientoProblema,
        String justificacion,
        String objetivoGeneral,
        List<String> objetivosEspecificos,
        String metodologia,
        String impacto,
        List<String> palabrasClave,
        Short ano,
        /**
         * Quién es el autor, para comparar. El nombre de al lado es para leer y
         * no sirve para decidir: dos personas pueden llamarse igual y una misma
         * persona puede editarse el nombre en su perfil, así que una interfaz
         * que compare nombres acierta por casualidad.
         *
         * <p>No filtra nada: este detalle solo lo ven el dueño, su profesor
         * tutor asignado y un administrador —a un tercero se le responde 404—, y
         * el repositorio público usa otra proyección.
         */
        Long autorId,
        String autorPrincipal,
        boolean autorizaPublicacion,
        /**
         * Por dónde iba el autor la última vez. Viaja siempre, también en un
         * proyecto que ya no se puede editar: ahí el formulario se abre en solo
         * lectura, y abrirlo por el paso donde se dejó sigue siendo mejor que
         * devolverlo al principio.
         */
        String pasoGuardado,
        /**
         * Los lugares donde se aplica el proyecto (modelo multi-localización de
         * MGA). Viajan siempre, incluso vacíos: la ausencia de la clave y una
         * lista vacía significarían lo mismo para el cliente, y entonces no
         * habría forma de distinguir «no tiene ninguno» de «esta versión de la
         * API no los devuelve».
         */
        List<UbicacionResponse> ubicaciones,
        String comunidad,
        String aliadoComunitario,
        Integer beneficiarios,
        String periodoAcademico,
        String coautores,
        Instant recibidoEl,
        Instant creadoEl,
        Instant actualizadoEl) {

    public static ProyectoResponse de(
            ProjectEntity proyecto, String autorPrincipal,
            boolean autorizaPublicacion, Instant recibidoEl) {
        return de(proyecto, autorPrincipal, null, autorizaPublicacion, recibidoEl);
    }

    public static ProyectoResponse de(
            ProjectEntity proyecto, String autorPrincipal, String tutorNombre,
            boolean autorizaPublicacion, Instant recibidoEl) {

        return new ProyectoResponse(
                proyecto.getId(),
                proyecto.getCode(),
                proyecto.getTitle(),
                proyecto.getStatus().valorPersistido(),
                proyecto.getCategoryId(),
                proyecto.getProjectTypeId(),
                proyecto.getMunicipalityId(),
                proyecto.getGroupId(),
                proyecto.getTutorId(),
                tutorNombre,
                proyecto.getSummary(),
                proyecto.getProblemStatement(),
                proyecto.getJustification(),
                proyecto.getGeneralObjective(),
                proyecto.getSpecificObjectives(),
                proyecto.getMethodology(),
                proyecto.getImpact(),
                proyecto.getKeywords(),
                proyecto.getYear(),
                proyecto.getOwnerId(),
                autorPrincipal,
                autorizaPublicacion,
                proyecto.getDraftStep().valorPersistido(),
                proyecto.getLocations().stream().map(UbicacionResponse::de).toList(),
                proyecto.getCommunityName(),
                proyecto.getCommunityAlly(),
                proyecto.getBeneficiariesCount(),
                proyecto.getAcademicPeriod(),
                proyecto.getCoauthors(),
                recibidoEl,
                proyecto.getCreatedAt(),
                proyecto.getUpdatedAt());
    }

    /**
     * Un lugar del proyecto tal como se devuelve.
     *
     * <p>Sin identificador a propósito: las ubicaciones se reemplazan en bloque
     * al guardar, así que un identificador solo serviría para intentar editar
     * una de otro proyecto. Lo que el cliente necesita para volver a mandarlas
     * es exactamente lo que lleva.
     */
    public record UbicacionResponse(
            Long municipioId,
            String centroPoblado,
            String resguardo,
            boolean poblacionAfectada,
            boolean poblacionObjetivo,
            java.math.BigDecimal latitud,
            java.math.BigDecimal longitud) {

        static UbicacionResponse de(
                com.ideario.banco.project.domain.ProjectLocationEntity fila) {
            return new UbicacionResponse(
                    fila.getMunicipalityId(),
                    fila.getPopulatedCenter(),
                    fila.getReservation(),
                    fila.isAffectedPopulation(),
                    fila.isTargetPopulation(),
                    fila.getLatitude(),
                    fila.getLongitude());
        }
    }
}
