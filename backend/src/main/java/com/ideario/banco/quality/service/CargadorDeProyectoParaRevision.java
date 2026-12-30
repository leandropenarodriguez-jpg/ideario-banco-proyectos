package com.ideario.banco.quality.service;

import com.ideario.banco.quality.domain.Capacidad;
import com.ideario.banco.project.service.DatosDeProyectoParaRevision;
import com.ideario.banco.project.service.ProyectoService;
import com.ideario.banco.publicrepo.service.CandidatoPublicado;
import com.ideario.banco.publicrepo.service.ConsultaDeCandidatosPublicados;
import com.ideario.banco.quality.domain.ProyectoParaRevision;
import com.ideario.banco.territorial.service.ContencionMunicipalService;
import com.ideario.banco.valuechain.domain.DatosDeCadenaParaRevision;
import com.ideario.banco.valuechain.domain.TipoDeIndicador;
import com.ideario.banco.valuechain.service.CadenaDeValorService;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Arma una sola fotografía y mantiene las consultas fuera de las capacidades.
 *
 * <p>Cada módulo entrega escalares por su frontera. Juntar aquí entidades o
 * leer directamente sus tablas ahorraría una llamada hoy a cambio de borrar la
 * propiedad de los datos para siempre; las comprobaciones reciben el resultado
 * ya ensamblado y hacen cero viajes a la base.
 */
@Service
public class CargadorDeProyectoParaRevision {

    private static final DatosDeCadenaParaRevision CADENA_VACIA =
            new DatosDeCadenaParaRevision(
                    List.of(), List.of(), List.of(), List.of(), List.of());

    private final ProyectoService proyectos;
    private final CadenaDeValorService cadenas;
    private final ConsultaDeCandidatosPublicados publicados;
    private final ContencionMunicipalService contencion;

    public CargadorDeProyectoParaRevision(
            ProyectoService proyectos,
            CadenaDeValorService cadenas,
            ConsultaDeCandidatosPublicados publicados,
            ContencionMunicipalService contencion) {
        this.proyectos = proyectos;
        this.cadenas = cadenas;
        this.publicados = publicados;
        this.contencion = contencion;
    }

    @Transactional
    public DatosDeProyectoParaRevision cargarDatosDelProyecto(
            Long proyectoId, Long usuarioId) {
        // Esta frontera va primero: además de aportar la ficha, es la barrera
        // IDOR. Si el proyecto es ajeno, ninguna consulta posterior confirma
        // cadena, título publicado ni ubicación alguna.
        return proyectos.datosParaRevision(proyectoId, usuarioId);
    }

    /** Completa la fotografía solo con los agregados que alguna revisión usará. */
    @Transactional
    public ProyectoParaRevision completar(
            DatosDeProyectoParaRevision proyecto,
            Collection<Capacidad> capacidadesPermitidas) {

        EnumSet<Capacidad> abiertas = capacidadesPermitidas == null
                || capacidadesPermitidas.isEmpty()
                ? EnumSet.noneOf(Capacidad.class)
                : EnumSet.copyOf(capacidadesPermitidas);
        boolean necesitaCadena = abiertas.contains(Capacidad.CADENA_DE_VALOR)
                || abiertas.contains(Capacidad.INDICADORES_MEDIBLES);
        DatosDeCadenaParaRevision cadena = necesitaCadena
                ? cadenas.leerParaRevision(proyecto.id())
                : CADENA_VACIA;
        List<CandidatoPublicado> candidatos = abiertas.contains(Capacidad.POSIBLE_DUPLICADO)
                ? publicados.para(proyecto.id(), proyecto.titulo())
                : List.of();

        return new ProyectoParaRevision(
                proyecto.id(),
                proyecto.propietarioId(),
                proyecto.codigo(),
                proyecto.titulo(),
                proyecto.municipioPrincipalId(),
                proyecto.camposFaltantes(),
                cadena(cadena, proyecto.cadenaDeclarada()),
                ubicaciones(proyecto),
                candidatos.stream()
                        .map(CargadorDeProyectoParaRevision::publicado)
                        .toList());
    }

    private static ProyectoParaRevision.Cadena cadena(
            DatosDeCadenaParaRevision datos, boolean declarada) {
        return new ProyectoParaRevision.Cadena(
                declarada,
                datos.causas().stream()
                        .map(causa -> new ProyectoParaRevision.Causa(
                                causa.indice(),
                                causa.descripcion(),
                                causa.indiceDeLaCausaPadre()))
                        .toList(),
                datos.objetivos().stream()
                        .map(objetivo -> new ProyectoParaRevision.Objetivo(
                                objetivo.indice(),
                                objetivo.descripcion(),
                                objetivo.indiceDeLaCausa()))
                        .toList(),
                datos.productos().stream()
                        .map(producto -> new ProyectoParaRevision.Producto(
                                producto.indice(),
                                producto.nombre(),
                                producto.indiceDelObjetivo()))
                        .toList(),
                datos.actividades().stream()
                        .map(actividad -> new ProyectoParaRevision.Actividad(
                                actividad.indice(),
                                actividad.nombre(),
                                actividad.indiceDelProducto()))
                        .toList(),
                datos.indicadores().stream()
                        .map(CargadorDeProyectoParaRevision::indicador)
                        .toList());
    }

    private static ProyectoParaRevision.Indicador indicador(
            DatosDeCadenaParaRevision.Indicador indicador) {
        ProyectoParaRevision.TipoDeIndicador tipo = indicador.tipo() == TipoDeIndicador.PRODUCTO
                ? ProyectoParaRevision.TipoDeIndicador.PRODUCTO
                : ProyectoParaRevision.TipoDeIndicador.GESTION;
        return new ProyectoParaRevision.Indicador(
                indicador.indice(),
                tipo,
                indicador.nombre(),
                indicador.indiceDelProducto(),
                indicador.indiceDeLaActividad(),
                indicador.unidad(),
                indicador.lineaBase(),
                indicador.meta());
    }

    /**
     * Las ubicaciones, ya con el veredicto de contención resuelto.
     *
     * <p>Hasta este bloque el último campo era un {@code null} fijo, y por eso
     * {@code CoherenciaTerritorialDeterminista} solo detectaba ausencias. Ahora
     * lleva el veredicto real, y la capacidad no cambió ni una línea: su
     * comparación con {@code Boolean.FALSE.equals(...)} ya estaba preparada para
     * los tres estados.
     *
     * <p><strong>La coordenada sale de {@code project_locations}, no de la vista
     * de lectura territorial.</strong> Esa vista hace
     * {@code COALESCE(ubicacion.latitude, municipio.latitude)}, así que una
     * ubicación sin punto declarado saldría con el centroide del municipio —que
     * está dentro por definición— y la comprobación se aprobaría a sí misma
     * justo donde más falta hace. Quien optimice esto en el futuro tiene que
     * saber por qué está donde está.
     */
    private List<ProyectoParaRevision.Ubicacion> ubicaciones(
            DatosDeProyectoParaRevision proyecto) {

        List<ContencionMunicipalService.PuntoDeclarado> puntos =
                proyecto.ubicaciones().stream()
                        .filter(u -> u.municipioId() != null
                                && u.latitud() != null && u.longitud() != null)
                        .map(u -> new ContencionMunicipalService.PuntoDeclarado(
                                u.municipioId(), u.latitud(), u.longitud()))
                        .toList();

        Map<Long, Boolean> veredictos = contencion.resolver(puntos);

        return proyecto.ubicaciones().stream()
                .map(u -> new ProyectoParaRevision.Ubicacion(
                        u.indice(),
                        u.municipioId(),
                        u.latitud(),
                        u.longitud(),
                        u.municipioId() == null || u.latitud() == null || u.longitud() == null
                                ? null
                                : veredictos.get(u.municipioId())))
                .toList();
    }

    private static ProyectoParaRevision.ProyectoPublicado publicado(
            CandidatoPublicado candidato) {
        return new ProyectoParaRevision.ProyectoPublicado(
                candidato.codigo(),
                candidato.titulo(),
                candidato.enlace(),
                candidato.porcentajeParecido());
    }
}
