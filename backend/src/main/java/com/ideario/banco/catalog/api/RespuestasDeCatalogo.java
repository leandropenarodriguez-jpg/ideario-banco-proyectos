package com.ideario.banco.catalog.api;

import com.ideario.banco.catalog.domain.CategoryEntity;
import com.ideario.banco.catalog.domain.ProjectTypeEntity;

public final class RespuestasDeCatalogo {

    private RespuestasDeCatalogo() {
    }

    /** La clave viaja porque el frontend colorea cada barra a partir de ella. */
    public record CategoriaResponse(Long id, String nombre, String clave, boolean activa) {

        public static CategoriaResponse de(CategoryEntity categoria) {
            return new CategoriaResponse(
                    categoria.getId(), categoria.getName(),
                    categoria.getSlug(), categoria.isActive());
        }
    }

    public record TipoProyectoResponse(Long id, String nombre, boolean activo) {

        public static TipoProyectoResponse de(ProjectTypeEntity tipo) {
            return new TipoProyectoResponse(tipo.getId(), tipo.getName(), tipo.isActive());
        }
    }
}
