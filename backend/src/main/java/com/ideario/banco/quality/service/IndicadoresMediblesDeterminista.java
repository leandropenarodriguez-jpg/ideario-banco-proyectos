package com.ideario.banco.quality.service;

import com.ideario.banco.quality.domain.Capacidad;
import com.ideario.banco.quality.domain.ElementoRevisado;
import com.ideario.banco.quality.domain.GravedadDelHallazgo;
import com.ideario.banco.quality.domain.Hallazgo;
import com.ideario.banco.quality.domain.ProyectoParaRevision;
import com.ideario.banco.quality.domain.TipoDeElementoRevisado;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/** Comprueba presencia y campos medibles sin opinar sobre la calidad del indicador. */
@Component
public final class IndicadoresMediblesDeterminista implements CapacidadDeterminista {

    private static final GravedadDelHallazgo GRAVEDAD =
            GravedadDelHallazgo.CONVIENE_CORREGIR;

    @Override
    public Capacidad capacidad() {
        return Capacidad.INDICADORES_MEDIBLES;
    }

    @Override
    public List<Hallazgo> revisar(ProyectoParaRevision proyecto) {
        ProyectoParaRevision.Cadena cadena = proyecto.cadena();
        if (!cadena.declarada()) {
            // La capacidad de cadena emite el único aviso del proyecto legado;
            // repetir aquí defectos de algo que nunca declaró sería una avalancha.
            return List.of();
        }

        List<Hallazgo> hallazgos = new ArrayList<>();
        for (ProyectoParaRevision.Producto producto : cadena.productos()) {
            List<ProyectoParaRevision.Indicador> indicadoresDelProducto =
                    indicadoresDelProducto(producto.indice(), cadena.indicadores());
            if (indicadoresDelProducto.isEmpty()) {
                hallazgos.add(Hallazgo.de(
                        elementoDeProducto(producto),
                        GRAVEDAD,
                        "Añade un indicador de producto que permita medir esta entrega."));
                continue;
            }
            indicadoresDelProducto.forEach(indicador -> revisarIndicador(indicador, hallazgos));
        }
        return List.copyOf(hallazgos);
    }

    private static List<ProyectoParaRevision.Indicador> indicadoresDelProducto(
            int indiceDelProducto, List<ProyectoParaRevision.Indicador> indicadores) {
        return indicadores.stream()
                .filter(indicador -> indicador.tipo()
                        == ProyectoParaRevision.TipoDeIndicador.PRODUCTO)
                .filter(indicador -> indicador.indiceDelProducto() != null
                        && indicador.indiceDelProducto() == indiceDelProducto)
                .toList();
    }

    private static void revisarIndicador(
            ProyectoParaRevision.Indicador indicador, List<Hallazgo> hallazgos) {
        ElementoRevisado elemento = elementoDeIndicador(indicador);
        if (indicador.unidad() == null || indicador.unidad().isBlank()) {
            hallazgos.add(Hallazgo.de(
                    elemento,
                    GRAVEDAD,
                    "Indica la unidad con la que se mide este indicador de producto."));
        }
        if (indicador.lineaBase() == null) {
            hallazgos.add(Hallazgo.de(
                    elemento,
                    GRAVEDAD,
                    "Indica el valor inicial desde el que se medirá este indicador de "
                            + "producto."));
        }
        if (indicador.meta() == null) {
            hallazgos.add(Hallazgo.de(
                    elemento,
                    GRAVEDAD,
                    "Indica el valor que este indicador de producto debe alcanzar."));
        }
    }

    private static ElementoRevisado elementoDeProducto(ProyectoParaRevision.Producto producto) {
        return new ElementoRevisado(
                TipoDeElementoRevisado.PRODUCTO,
                Integer.toString(producto.indice()),
                producto.nombre());
    }

    private static ElementoRevisado elementoDeIndicador(
            ProyectoParaRevision.Indicador indicador) {
        return new ElementoRevisado(
                TipoDeElementoRevisado.INDICADOR,
                Integer.toString(indicador.indice()),
                indicador.nombre());
    }
}
