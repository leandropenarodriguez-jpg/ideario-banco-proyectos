package com.ideario.banco.valuechain.api;

import com.ideario.banco.valuechain.domain.CadenaDeValor;
import com.ideario.banco.valuechain.domain.TipoDeIndicador;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.util.List;

/**
 * Lo que entra y lo que sale.
 *
 * <p><strong>Ni {@code estado}, ni {@code ownerId}, ni {@code derechos} existen
 * en ningún DTO de entrada.</strong> No es que se ignoren: no hay campo donde
 * ponerlos, que es lo único que cierra del todo el riesgo de asignación masiva.
 *
 * <p>Las relaciones viajan por <strong>índice</strong> y no por identificador.
 * Cuando el autor guarda por primera vez, los elementos aún no existen en la
 * base y no hay identificador que citar; y en un reemplazo completo los antiguos
 * dejan de existir. El índice hace el mensaje autosuficiente y validable entero
 * antes de tocar nada.
 */
public final class DtosDeCadenaDeValor {

    private DtosDeCadenaDeValor() {
    }

    /** El cuerpo del reemplazo. */
    public record CadenaRequest(
            @Valid List<CausaRequest> causas,
            @Valid List<EfectoRequest> efectos,
            @Valid List<ObjetivoRequest> objetivos,
            @Valid List<ProductoRequest> productos,
            @Valid List<ActividadRequest> actividades,
            @Valid List<IndicadorRequest> indicadores) {

        public CadenaDeValor aDominio() {
            return new CadenaDeValor(
                    lista(causas).stream()
                            .map(causa -> new CadenaDeValor.Causa(
                                    causa.descripcion(), causa.indiceDelPadre()))
                            .toList(),
                    lista(efectos).stream()
                            .map(efecto -> new CadenaDeValor.Efecto(
                                    efecto.descripcion(), efecto.indiceDelPadre()))
                            .toList(),
                    lista(objetivos).stream()
                            .map(objetivo -> new CadenaDeValor.ObjetivoEspecifico(
                                    objetivo.descripcion(), objetivo.indiceDeLaCausa()))
                            .toList(),
                    lista(productos).stream()
                            .map(producto -> new CadenaDeValor.Producto(
                                    producto.nombre(), producto.descripcion(),
                                    producto.indiceDelObjetivo()))
                            .toList(),
                    lista(actividades).stream()
                            .map(actividad -> new CadenaDeValor.Actividad(
                                    actividad.nombre(), actividad.descripcion(),
                                    actividad.indiceDelProducto()))
                            .toList(),
                    lista(indicadores).stream()
                            .map(IndicadorRequest::aDominio)
                            .toList());
        }

        private static <T> List<T> lista(List<T> valor) {
            return valor == null ? List.of() : valor;
        }
    }

    public record CausaRequest(
            @NotBlank String descripcion,
            @PositiveOrZero Integer indiceDelPadre) {
    }

    public record EfectoRequest(
            @NotBlank String descripcion,
            @PositiveOrZero Integer indiceDelPadre) {
    }

    public record ObjetivoRequest(
            @NotBlank String descripcion,
            @PositiveOrZero Integer indiceDeLaCausa) {
    }

    public record ProductoRequest(
            @NotBlank String nombre,
            String descripcion,
            @NotNull @PositiveOrZero Integer indiceDelObjetivo) {
    }

    public record ActividadRequest(
            @NotBlank String nombre,
            String descripcion,
            @NotNull @PositiveOrZero Integer indiceDelProducto) {
    }

    public record IndicadorRequest(
            @NotBlank String tipo,
            @NotNull @PositiveOrZero Integer indiceDelPadre,
            @NotBlank String nombre,
            String unidad,
            BigDecimal lineaBase,
            BigDecimal meta,
            String formula,
            String fuenteDeVerificacion,
            Boolean acumulativo,
            Boolean principal) {

        CadenaDeValor.Indicador aDominio() {
            return new CadenaDeValor.Indicador(
                    TipoDeIndicador.desdeValorPersistido(tipo), indiceDelPadre, nombre,
                    unidad, lineaBase, meta, formula, fuenteDeVerificacion,
                    Boolean.TRUE.equals(acumulativo), Boolean.TRUE.equals(principal));
        }
    }

    // ----- salida ------------------------------------------------------------

    public record CadenaResponse(
            List<CausaResponse> causas,
            List<CausaResponse> efectos,
            List<ObjetivoResponse> objetivos,
            List<ProductoResponse> productos,
            List<ActividadResponse> actividades,
            List<IndicadorResponse> indicadores) {

        public static CadenaResponse de(CadenaDeValor cadena) {
            return new CadenaResponse(
                    cadena.causas().stream()
                            .map(causa -> new CausaResponse(
                                    causa.descripcion(), causa.indiceDelPadre(),
                                    causa.esDirecta()))
                            .toList(),
                    cadena.efectos().stream()
                            .map(efecto -> new CausaResponse(
                                    efecto.descripcion(), efecto.indiceDelPadre(),
                                    efecto.esDirecto()))
                            .toList(),
                    cadena.objetivos().stream()
                            .map(objetivo -> new ObjetivoResponse(
                                    objetivo.descripcion(), objetivo.indiceDeLaCausa()))
                            .toList(),
                    cadena.productos().stream()
                            .map(producto -> new ProductoResponse(
                                    producto.nombre(), producto.descripcion(),
                                    producto.indiceDelObjetivo()))
                            .toList(),
                    cadena.actividades().stream()
                            .map(actividad -> new ActividadResponse(
                                    actividad.nombre(), actividad.descripcion(),
                                    actividad.indiceDelProducto()))
                            .toList(),
                    cadena.indicadores().stream()
                            .map(indicador -> new IndicadorResponse(
                                    indicador.tipo().valorPersistido(),
                                    indicador.indiceDelPadre(), indicador.nombre(),
                                    indicador.unidad(), indicador.lineaBase(),
                                    indicador.meta(), indicador.formula(),
                                    indicador.fuenteDeVerificacion(),
                                    indicador.acumulativo(), indicador.principal()))
                            .toList());
        }
    }

    /** Sirve igual para causas y efectos: tienen la misma forma. */
    public record CausaResponse(String descripcion, Integer indiceDelPadre, boolean directa) {
    }

    public record ObjetivoResponse(String descripcion, Integer indiceDeLaCausa) {
    }

    public record ProductoResponse(String nombre, String descripcion, Integer indiceDelObjetivo) {
    }

    public record ActividadResponse(String nombre, String descripcion, Integer indiceDelProducto) {
    }

    public record IndicadorResponse(
            String tipo, Integer indiceDelPadre, String nombre, String unidad,
            BigDecimal lineaBase, BigDecimal meta, String formula,
            String fuenteDeVerificacion, boolean acumulativo, boolean principal) {
    }
}
