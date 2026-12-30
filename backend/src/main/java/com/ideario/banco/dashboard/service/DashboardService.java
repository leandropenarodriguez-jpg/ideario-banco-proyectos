package com.ideario.banco.dashboard.service;

import com.ideario.banco.dashboard.api.ResumenDashboardResponse;
import com.ideario.banco.dashboard.api.ResumenDashboardResponse.Actividad;
import com.ideario.banco.dashboard.api.ResumenDashboardResponse.Autor;
import com.ideario.banco.dashboard.api.ResumenDashboardResponse.ConteoPorClave;
import com.ideario.banco.dashboard.api.ResumenDashboardResponse.Indicador;
import com.ideario.banco.dashboard.api.ResumenDashboardResponse.ProyectoResumen;
import com.ideario.banco.dashboard.api.ResumenDashboardResponse.PuntoMensual;
import com.ideario.banco.dashboard.api.ResumenDashboardResponse.Ubicacion;
import com.ideario.banco.dashboard.repository.DashboardRepository;
import com.ideario.banco.dashboard.repository.FilasDelResumen;
import com.ideario.banco.project.domain.ProjectStatus;
import com.ideario.banco.shared.domain.TipoDeAutor;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DashboardService {

    static final int MAXIMO_PROYECTOS_RECIENTES = 9;
    static final int MAXIMO_ACTIVIDADES = 3;

    private static final String SIN_TITULO = "proyecto sin título";

    private final DashboardRepository dashboardRepository;

    public DashboardService(DashboardRepository dashboardRepository) {
        this.dashboardRepository = dashboardRepository;
    }

    @Transactional(readOnly = true)
    public ResumenDashboardResponse resumen() {
        Map<String, Integer> porEstado = dashboardRepository.conteoPorEstado().stream()
                .collect(Collectors.toMap(
                        FilasDelResumen.ConteoDeEstado::estado, FilasDelResumen.ConteoDeEstado::total));
        FilasDelResumen.Totales totales = dashboardRepository.totales();

        return new ResumenDashboardResponse(
                indicadores(totales, porEstado),
                enviosPorMes(),
                porEstado(porEstado),
                porCategoria(),
                actividadReciente(),
                proyectosRecientes());
    }

    private List<Indicador> indicadores(FilasDelResumen.Totales totales, Map<String, Integer> porEstado) {
        int enviados = conteo(porEstado, ProjectStatus.ENVIADO);
        int enRevision = conteo(porEstado, ProjectStatus.EN_REVISION);
        int aprobados = conteo(porEstado, ProjectStatus.APROBADO);
        int publicados = conteo(porEstado, ProjectStatus.PUBLICADO);
        String mesEnCurso = EtiquetasDelResumen.mesLargo(LocalDate.now());

        // El orden es contrato: el frontend asigna icono y tono por posición.
        return List.of(
                new Indicador("Proyectos totales", totales.proyectos(),
                        "+" + totales.proyectosDelMes() + " en " + mesEnCurso),
                new Indicador("Pendientes de revisión", enviados + enRevision,
                        enviados + " enviados · " + enRevision + " en revisión"),
                new Indicador("Aprobados", aprobados + publicados,
                        publicados + " ya publicados"),
                new Indicador("Usuarios registrados", totales.usuarios(),
                        totales.profesoresPendientes() + " profesores por aprobar"));
    }

    /** Los ocho estados siempre presentes y en orden de ciclo de vida. */
    private List<ConteoPorClave> porEstado(Map<String, Integer> conteos) {
        return EtiquetasDelResumen.ORDEN_DE_ESTADOS.stream()
                .map(estado -> new ConteoPorClave(
                        estado.valorPersistido(),
                        EtiquetasDelResumen.de(estado),
                        conteo(conteos, estado)))
                .toList();
    }

    private List<ConteoPorClave> porCategoria() {
        return dashboardRepository.conteoPorCategoria().stream()
                .map(fila -> new ConteoPorClave(fila.clave(), fila.etiqueta(), fila.total()))
                .toList();
    }

    private List<PuntoMensual> enviosPorMes() {
        return dashboardRepository.enviosDeLosUltimosDoceMeses().stream()
                .map(fila -> new PuntoMensual(EtiquetasDelResumen.mesCorto(fila.mes()), fila.total()))
                .toList();
    }

    private List<Actividad> actividadReciente() {
        return dashboardRepository.actividadReciente(MAXIMO_ACTIVIDADES).stream()
                .map(fila -> new Actividad(
                        fila.id(),
                        fila.tipo(),
                        descripcionDe(fila),
                        fila.codigoProyecto(),
                        fila.fecha()))
                .toList();
    }

    private List<ProyectoResumen> proyectosRecientes() {
        return dashboardRepository.proyectosRecientes(MAXIMO_PROYECTOS_RECIENTES).stream()
                .map(fila -> new ProyectoResumen(
                        fila.id(),
                        fila.codigo(),
                        fila.titulo(),
                        fila.categoria(),
                        new Ubicacion(fila.departamento(), fila.municipio()),
                        fila.estado(),
                        new Autor(fila.autorId(), fila.autorNombre(),
                                TipoDeAutor.desdeRol(fila.autorRol())),
                        fila.publicadoEl()))
                .toList();
    }

    private static String descripcionDe(FilasDelResumen.Actividad fila) {
        String titulo = fila.tituloProyecto() == null ? SIN_TITULO : "«" + fila.tituloProyecto() + "»";
        return switch (fila.tipo()) {
            case "envio" -> fila.actor() + " envió " + titulo + " a revisión";
            case "aprobacion" -> fila.actor() + " aprobó " + titulo;
            case "devolucion" -> fila.actor() + " devolvió " + titulo + " con observaciones";
            case "rechazo" -> fila.actor() + " rechazó " + titulo;
            case "publicacion" -> fila.actor() + " publicó " + titulo;
            case "usuario" -> fila.actor() + " creó su cuenta";
            case "documento" -> fila.actor() + " adjuntó un documento a " + titulo;
            default -> throw new IllegalStateException("Tipo de actividad no contemplado: " + fila.tipo());
        };
    }

    private static int conteo(Map<String, Integer> conteos, ProjectStatus estado) {
        return conteos.getOrDefault(estado.valorPersistido(), 0);
    }
}
