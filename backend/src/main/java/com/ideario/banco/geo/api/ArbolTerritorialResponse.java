package com.ideario.banco.geo.api;

import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * El territorio en tres niveles, tal como lo despliega el filtro de zona:
 * región → departamento → municipio.
 *
 * <p>Va anidado y no en tres listas planas porque el acordeón necesita saber de
 * quién cuelga cada cosa; con listas sueltas esa relación habría que rehacerla
 * en el cliente, y sería la segunda copia de una verdad que ya está en la base.
 */
@Schema(name = "ArbolTerritorial", description = "Regiones con sus departamentos y municipios")
public record ArbolTerritorialResponse(List<Region> regiones) {

    /**
     * Una región cerrada llega igual que una abierta, con {@code habilitada} en
     * falso y sin departamentos: la lista las enseña todas y deshabilita las que
     * no operan, para que abrir una sea cambiar el dato.
     */
    public record Region(
            Long id,
            String nombre,
            String clave,
            boolean habilitada,
            List<Departamento> departamentos) {
    }

    public record Departamento(Long id, String nombre, String codigoDane, List<Municipio> municipios) {
    }

    public record Municipio(Long id, String nombre, String codigoDane) {
    }
}