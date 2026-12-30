package com.ideario.banco.project.api;

import com.ideario.banco.project.repository.FilaDeCatalogo;
import com.ideario.banco.shared.domain.TipoDeAutor;
import java.time.Instant;

/**
 * Un proyecto tal como lo pinta la tarjeta del catálogo.
 *
 * <p>Los nombres de los campos coinciden a propósito con los del resumen del
 * panel de control: la tarjeta es la misma pieza en las dos pantallas, y con la
 * misma forma de datos no hay que traducir nada en el cliente para reutilizarla.
 *
 * <p>Aun así se declara aparte y no se importa la del panel. Son dos contratos
 * públicos distintos; compartir el registro haría que tocar el panel cambiara en
 * silencio la respuesta del catálogo.
 */
public record ProyectoDeCatalogoResponse(
        Long id,
        String codigo,
        String titulo,
        Short ano,
        String categoria,
        /*
         * La naturaleza del proyecto, que hasta ahora se capturaba y no viajaba.
         *
         * Es un eje ORTOGONAL a la categoría —un proyecto de innovación puede ser
         * agropecuario— así que van los dos y no uno compuesto. Sin esto, la
         * pantalla podía filtrar por tipo pero no enseñar cuál era.
         */
        Long tipoId,
        String tipo,
        Ubicacion ubicacion,
        String estado,
        Autor autor,
        Instant creadoEl,
        Instant recibidoEl) {

    public record Ubicacion(String departamento, String municipio) {
    }

    /** Solo lo publicable: ni correo ni estado de cuenta (RN-010). */
    public record Autor(Long id, String nombre, String tipoAutor) {
    }

    public static ProyectoDeCatalogoResponse de(FilaDeCatalogo fila) {
        return new ProyectoDeCatalogoResponse(
                fila.id(),
                fila.codigo(),
                fila.titulo(),
                fila.ano(),
                fila.categoria(),
                fila.tipoId(),
                fila.tipo(),
                new Ubicacion(fila.departamento(), fila.municipio()),
                fila.estado(),
                new Autor(fila.autorId(), fila.autorNombre(), TipoDeAutor.desdeRol(fila.autorRol())),
                fila.creadoEl(),
                fila.recibidoEl());
    }
}
