package com.ideario.banco.project.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ideario.banco.project.domain.ProjectStatus.Actor;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProjectEntityTest {

    private static final Long DUENO = 21L;
    private static final Long OTRO_USUARIO = 34L;

    private static ProjectEntity borrador() {
        return ProjectEntity.crearBorrador("PRY-2026-0148", DUENO);
    }

    private static FichaProyecto ficha() {
        return new FichaProyecto(
                "Biofertilizantes a partir de residuos de pesca artesanal",
                1L, 2L, 3L,
                "Resumen", "Problema", "Justificación", "Objetivo general",
                List.of("Objetivo 1", "Objetivo 2"),
                "Metodología", "Impacto",
                List.of("biofertilizantes", "pesca"),
                (short) 2026);
    }

    @Test
    void unProyectoNaceComoBorradorDeSuDueno() {
        ProjectEntity proyecto = borrador();

        assertThat(proyecto.getStatus()).isEqualTo(ProjectStatus.BORRADOR);
        assertThat(proyecto.getOwnerId()).isEqualTo(DUENO);
        assertThat(proyecto.getCode()).isEqualTo("PRY-2026-0148");
        assertThat(proyecto.isSdgDeclarationRequired()).isFalse();
    }

    @Test
    void noSeCreaUnProyectoSinCodigoNiSinDueno() {
        assertThatThrownBy(() -> ProjectEntity.crearBorrador(" ", DUENO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ProjectEntity.crearBorrador("PRY-2026-0001", null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void elDuenoEditaLaFichaDeUnBorrador() {
        ProjectEntity proyecto = borrador();

        proyecto.actualizarFicha(ficha(), DUENO);

        assertThat(proyecto.getTitle()).startsWith("Biofertilizantes");
        assertThat(proyecto.getSpecificObjectives()).hasSize(2);
        assertThat(proyecto.getKeywords()).containsExactly("biofertilizantes", "pesca");
    }

    @Test
    void unProyectoNaceEnElPrimerPasoDelFormulario() {
        assertThat(borrador().getDraftStep()).isEqualTo(PasoDeBorrador.primero());
    }

    @Test
    void elDuenoMueveElMarcadorDeSuBorrador() {
        ProjectEntity proyecto = borrador();

        proyecto.marcarPaso(PasoDeBorrador.DOCUMENTOS, DUENO);

        assertThat(proyecto.getDraftStep()).isEqualTo(PasoDeBorrador.DOCUMENTOS);
    }

    /**
     * La invariante vive en la entidad y no solo en el servicio: aunque mañana
     * alguien añada otro camino de escritura y olvide la comprobación, el
     * marcador de un proyecto ajeno sigue sin poder moverse.
     */
    @Test
    void otroUsuarioNoPuedeMoverElMarcador() {
        ProjectEntity proyecto = borrador();

        assertThatThrownBy(() -> proyecto.marcarPaso(PasoDeBorrador.ENVIO, OTRO_USUARIO))
                .isInstanceOf(IllegalStateException.class);
        assertThat(proyecto.getDraftStep()).isEqualTo(PasoDeBorrador.primero());
    }

    @Test
    void unProyectoYaEnviadoNoAdmiteMoverElMarcadorNiSiquieraPorSuDueno() {
        ProjectEntity proyecto = borrador();
        proyecto.cambiarEstado(ProjectStatus.ENVIADO, Actor.AUTOR);

        assertThatThrownBy(() -> proyecto.marcarPaso(PasoDeBorrador.ENVIO, DUENO))
                .isInstanceOf(IllegalStateException.class);
        assertThat(proyecto.getDraftStep()).isEqualTo(PasoDeBorrador.primero());
    }

    /** Nulo es «no lo muevas», no «vuelve al principio». */
    @Test
    void unPasoNuloDejaElMarcadorDondeEstaba() {
        ProjectEntity proyecto = borrador();
        proyecto.marcarPaso(PasoDeBorrador.UBICACION, DUENO);

        proyecto.marcarPaso(null, DUENO);

        assertThat(proyecto.getDraftStep()).isEqualTo(PasoDeBorrador.UBICACION);
    }

    @Test
    void otroUsuarioNoPuedeEditarLaFicha() {
        ProjectEntity proyecto = borrador();

        assertThatThrownBy(() -> proyecto.actualizarFicha(ficha(), OTRO_USUARIO))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("RN-003");
    }

    @Test
    void unProyectoEnviadoNoSeEditaNiSiquieraPorSuDueno() {
        ProjectEntity proyecto = borrador();
        proyecto.cambiarEstado(ProjectStatus.ENVIADO, Actor.AUTOR);

        assertThatThrownBy(() -> proyecto.actualizarFicha(ficha(), DUENO))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void unProyectoDevueltoVuelveASerEditablePorSuDueno() {
        ProjectEntity proyecto = borrador();
        proyecto.cambiarEstado(ProjectStatus.ENVIADO, Actor.AUTOR);
        proyecto.cambiarEstado(ProjectStatus.DEVUELTO, Actor.ADMINISTRADOR);

        proyecto.actualizarFicha(ficha(), DUENO);

        assertThat(proyecto.getTitle()).isNotNull();
    }

    @Test
    void elAutorNoPuedeAprobarSuPropioProyecto() {
        ProjectEntity proyecto = borrador();
        proyecto.cambiarEstado(ProjectStatus.ENVIADO, Actor.AUTOR);

        assertThatThrownBy(() -> proyecto.cambiarEstado(ProjectStatus.APROBADO, Actor.AUTOR))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ADMINISTRADOR");
        assertThat(proyecto.getStatus()).isEqualTo(ProjectStatus.ENVIADO);
    }

    @Test
    void unaTransicionIlegalNoAlteraElEstado() {
        ProjectEntity proyecto = borrador();

        assertThatThrownBy(() -> proyecto.cambiarEstado(ProjectStatus.PUBLICADO, Actor.ADMINISTRADOR))
                .isInstanceOf(IllegalStateException.class);
        assertThat(proyecto.getStatus()).isEqualTo(ProjectStatus.BORRADOR);
    }

    @Test
    void lasListasExpuestasSonInmutables() {
        ProjectEntity proyecto = borrador();
        proyecto.actualizarFicha(ficha(), DUENO);

        assertThatThrownBy(() -> proyecto.getKeywords().add("intruso"))
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
