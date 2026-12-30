package com.ideario.banco.territorial.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.ideario.banco.support.IntegracionApiTest;
import com.ideario.banco.territorial.domain.AlcanceTerritorial;
import com.ideario.banco.territorial.domain.EstadoTerritorial;
import com.ideario.banco.user.domain.RoleName;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class MapaTerritorialRepositoryTest extends IntegracionApiTest {

    @Autowired
    private MapaTerritorialRepository repositorio;

    private long autorId;

    @BeforeEach
    void preparar() {
        datos.limpiar();
        autorId = datos.crearUsuario(
                "repositorio.mapa@ideario.edu.co", "Autora Repositorio",
                "Adm1n.Ideario2026", RoleName.ESTUDIANTE, true, "aprobada");
    }

    @Test
    void laVistaAgrupaSoloElAlcanceYLosFiltrosResueltosEnSql() {
        long publicado = datos.crearProyecto(
                "PRY-REPO-MAPA-1", "Publicado", autorId, "publicado");
        datos.otorgarConsentimiento(publicado, autorId);
        datos.crearProyecto("PRY-REPO-MAPA-2", "Borrador", autorId, "borrador");

        var sinFiltro = repositorio.cobertura(
                AlcanceTerritorial.publico(),
                new FiltroTerritorial(null, null, null, null, null, null));
        var estadoNoVisible = repositorio.cobertura(
                AlcanceTerritorial.publico(),
                new FiltroTerritorial(null, EstadoTerritorial.BORRADOR, null, null, null, null));

        assertThat(sinFiltro.proyectosVisibles()).isOne();
        assertThat(sinFiltro.ubicables()).isOne();
        assertThat(estadoNoVisible.proyectosVisibles()).isZero();
    }
}
