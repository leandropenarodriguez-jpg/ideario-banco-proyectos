package com.ideario.banco.quality.service;

import com.ideario.banco.quality.domain.Capacidad;
import com.ideario.banco.quality.domain.ElementoRevisado;
import com.ideario.banco.quality.domain.GravedadDelHallazgo;
import com.ideario.banco.quality.domain.Hallazgo;
import com.ideario.banco.quality.domain.ProyectoParaRevision;
import com.ideario.banco.quality.domain.TipoDeElementoRevisado;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;

/** Cuenta y cruza las relaciones objetivas que exige la cadena de valor de la MGA. */
@Component
public final class CadenaDeValorDeterminista implements CapacidadDeterminista {

    private static final int MINIMO_DE_ACTIVIDADES_POR_PRODUCTO = 2;
    private static final GravedadDelHallazgo GRAVEDAD =
            GravedadDelHallazgo.CONVIENE_CORREGIR;

    @Override
    public Capacidad capacidad() {
        return Capacidad.CADENA_DE_VALOR;
    }

    @Override
    public List<Hallazgo> revisar(ProyectoParaRevision proyecto) {
        ProyectoParaRevision.Cadena cadena = proyecto.cadena();
        if (!cadena.declarada()) {
            return List.of(avisoDeCadenaNoDeclarada(proyecto.id()));
        }

        List<Hallazgo> hallazgos = new ArrayList<>();
        Set<Integer> indicesDeObjetivos = indicesDeObjetivos(cadena.objetivos());
        Set<Integer> objetivosConProducto = objetivosConProducto(
                cadena.productos(), indicesDeObjetivos);

        revisarObjetivosSinProducto(cadena.objetivos(), objetivosConProducto, hallazgos);
        revisarProductos(
                cadena.productos(), cadena.actividades(), indicesDeObjetivos, hallazgos);
        revisarCardinalidadDeCausas(cadena, proyecto.id(), hallazgos);
        revisarCausasNoAtacadas(cadena, hallazgos);
        return List.copyOf(hallazgos);
    }

    private static Hallazgo avisoDeCadenaNoDeclarada(Long proyectoId) {
        return Hallazgo.de(
                elementoDeCadena(proyectoId),
                GravedadDelHallazgo.INFORMATIVO,
                "Este proyecto todavía no tiene una cadena de valor declarada; "
                        + "complétala cuando vuelvas a editar su formulación.");
    }

    private static Set<Integer> indicesDeObjetivos(
            List<ProyectoParaRevision.Objetivo> objetivos) {
        Set<Integer> indices = new HashSet<>();
        objetivos.forEach(objetivo -> indices.add(objetivo.indice()));
        return indices;
    }

    private static Set<Integer> objetivosConProducto(
            List<ProyectoParaRevision.Producto> productos,
            Set<Integer> indicesDeObjetivos) {
        Set<Integer> resultado = new HashSet<>();
        productos.stream()
                .map(ProyectoParaRevision.Producto::indiceDelObjetivo)
                .filter(indicesDeObjetivos::contains)
                .forEach(resultado::add);
        return resultado;
    }

    private static void revisarObjetivosSinProducto(
            List<ProyectoParaRevision.Objetivo> objetivos,
            Set<Integer> objetivosConProducto,
            List<Hallazgo> hallazgos) {
        for (ProyectoParaRevision.Objetivo objetivo : objetivos) {
            if (!objetivosConProducto.contains(objetivo.indice())) {
                hallazgos.add(Hallazgo.de(
                        elementoDeObjetivo(objetivo),
                        GRAVEDAD,
                        "Añade al menos un producto que permita cumplir este objetivo "
                                + "específico."));
            }
        }
    }

    private static void revisarProductos(
            List<ProyectoParaRevision.Producto> productos,
            List<ProyectoParaRevision.Actividad> actividades,
            Set<Integer> indicesDeObjetivos,
            List<Hallazgo> hallazgos) {
        for (ProyectoParaRevision.Producto producto : productos) {
            if (!indicesDeObjetivos.contains(producto.indiceDelObjetivo())) {
                hallazgos.add(Hallazgo.de(
                        elementoDeProducto(producto),
                        GRAVEDAD,
                        "Asocia este producto con el objetivo específico al que responde."));
            }

            long totalDeActividades = actividades.stream()
                    .filter(actividad -> producto.indice() == actividad.indiceDelProducto())
                    .count();
            if (totalDeActividades < MINIMO_DE_ACTIVIDADES_POR_PRODUCTO) {
                hallazgos.add(Hallazgo.de(
                        elementoDeProducto(producto),
                        GRAVEDAD,
                        "Completa este producto hasta tener al menos dos actividades que "
                                + "permitan entregarlo."));
            }
        }
    }

    private static void revisarCardinalidadDeCausas(
            ProyectoParaRevision.Cadena cadena,
            Long proyectoId,
            List<Hallazgo> hallazgos) {
        long causasDirectas = cadena.causas().stream()
                .filter(ProyectoParaRevision.Causa::esDirecta)
                .count();
        if (causasDirectas != cadena.objetivos().size()) {
            hallazgos.add(Hallazgo.de(
                    elementoDeCadena(proyectoId),
                    GRAVEDAD,
                    "Ajusta los objetivos específicos: hay " + causasDirectas
                            + " causas directas y " + cadena.objetivos().size()
                            + " objetivos, y debe haber uno por cada causa directa."));
        }
    }

    private static void revisarCausasNoAtacadas(
            ProyectoParaRevision.Cadena cadena, List<Hallazgo> hallazgos) {
        Set<Integer> causasAtacadas = new HashSet<>();
        cadena.objetivos().stream()
                .map(ProyectoParaRevision.Objetivo::indiceDeLaCausa)
                .filter(java.util.Objects::nonNull)
                .forEach(causasAtacadas::add);

        for (ProyectoParaRevision.Causa causa : cadena.causas()) {
            if (causa.esDirecta() && !causasAtacadas.contains(causa.indice())) {
                hallazgos.add(Hallazgo.de(
                        elementoDeCausa(causa),
                        GRAVEDAD,
                        "Vincula esta causa directa con el objetivo específico que la "
                                + "resuelve."));
            }
        }
    }

    private static ElementoRevisado elementoDeCadena(Long proyectoId) {
        return new ElementoRevisado(
                TipoDeElementoRevisado.CADENA_DE_VALOR,
                proyectoId.toString(),
                "Cadena de valor");
    }

    private static ElementoRevisado elementoDeCausa(ProyectoParaRevision.Causa causa) {
        return new ElementoRevisado(
                TipoDeElementoRevisado.CAUSA,
                Integer.toString(causa.indice()),
                causa.descripcion());
    }

    private static ElementoRevisado elementoDeObjetivo(ProyectoParaRevision.Objetivo objetivo) {
        return new ElementoRevisado(
                TipoDeElementoRevisado.OBJETIVO,
                Integer.toString(objetivo.indice()),
                objetivo.descripcion());
    }

    private static ElementoRevisado elementoDeProducto(ProyectoParaRevision.Producto producto) {
        return new ElementoRevisado(
                TipoDeElementoRevisado.PRODUCTO,
                Integer.toString(producto.indice()),
                producto.nombre());
    }
}
