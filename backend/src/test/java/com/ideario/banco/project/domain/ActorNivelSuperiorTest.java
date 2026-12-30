package com.ideario.banco.project.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ideario.banco.project.domain.ProjectStatus.Actor;
import org.junit.jupiter.api.Test;

/** Bloque 1.F: jerarquía de actores y transiciones de reversión. */
class ActorNivelSuperiorTest {

    @Test
    void elNivelSuperiorSatisfaceLoQueExigeUnAdministrador() {
        assertThat(Actor.NIVEL_SUPERIOR.puedeActuarComo(Actor.ADMINISTRADOR)).isTrue();
        assertThat(Actor.NIVEL_SUPERIOR.puedeActuarComo(Actor.NIVEL_SUPERIOR)).isTrue();
    }

    /**
     * No cubre AUTOR, y no porque se le prohíba proponer —desde el 28-jul sí
     * propone— sino porque <strong>el rango no confiere autoría</strong>. Ser
     * autor es ser el dueño de <em>este</em> proyecto, no ocupar un puesto: cuando
     * el propietario envía uno suyo actúa como {@code Actor.AUTOR} por serlo, no
     * porque su rango lo cubra. Si la jerarquía lo cubriera, cualquier nivel
     * superior podría enviar el borrador de otra persona.
     */
    @Test
    void elNivelSuperiorNoActuaComoAutor() {
        assertThat(Actor.NIVEL_SUPERIOR.puedeActuarComo(Actor.AUTOR)).isFalse();
    }

    @Test
    void laJerarquiaNoVaEnSentidoContrario() {
        assertThat(Actor.ADMINISTRADOR.puedeActuarComo(Actor.NIVEL_SUPERIOR)).isFalse();
        assertThat(Actor.AUTOR.puedeActuarComo(Actor.ADMINISTRADOR)).isFalse();
        assertThat(Actor.ADMINISTRADOR.puedeActuarComo(Actor.AUTOR)).isFalse();
    }

    @Test
    void soloLoDecididoAdmiteReversion() {
        assertThat(ProjectStatus.APROBADO.admiteReversion()).isTrue();
        assertThat(ProjectStatus.RECHAZADO.admiteReversion()).isTrue();

        assertThat(ProjectStatus.BORRADOR.admiteReversion()).isFalse();
        assertThat(ProjectStatus.ENVIADO.admiteReversion()).isFalse();
        assertThat(ProjectStatus.EN_REVISION.admiteReversion()).isFalse();
        assertThat(ProjectStatus.DEVUELTO.admiteReversion()).isFalse();
        assertThat(ProjectStatus.PUBLICADO.admiteReversion()).isFalse();
        assertThat(ProjectStatus.ARCHIVADO.admiteReversion()).isFalse();
    }

    /** Vuelve a la bandeja marcado como reexaminado, no como envío nuevo. */
    @Test
    void laReversionDevuelveAEnRevision() {
        assertThat(ProjectStatus.APROBADO.destinoDeReversion()).contains(ProjectStatus.EN_REVISION);
        assertThat(ProjectStatus.RECHAZADO.destinoDeReversion()).contains(ProjectStatus.EN_REVISION);
        assertThat(ProjectStatus.BORRADOR.destinoDeReversion()).isEmpty();
    }

    @Test
    void unAdministradorNormalNoPuedeRevertirEnElDominio() {
        ProjectEntity proyecto = aprobado();

        assertThatThrownBy(() -> proyecto.revertirDecision(Actor.ADMINISTRADOR))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("NIVEL_SUPERIOR");
        assertThat(proyecto.getStatus()).isEqualTo(ProjectStatus.APROBADO);
    }

    @Test
    void elNivelSuperiorSiPuede() {
        ProjectEntity proyecto = aprobado();

        proyecto.revertirDecision(Actor.NIVEL_SUPERIOR);

        assertThat(proyecto.getStatus()).isEqualTo(ProjectStatus.EN_REVISION);
    }

    /**
     * La reversión va en su propia relación: el mapa de transiciones ordinarias
     * queda intacto, y por eso las 31 pruebas previas del enum siguen valiendo.
     */
    @Test
    void laReversionNoContaminaLasTransicionesOrdinarias() {
        assertThat(ProjectStatus.RECHAZADO.transicionesPermitidas())
                .containsExactly(ProjectStatus.ARCHIVADO);
        assertThat(ProjectStatus.APROBADO.permiteTransicionA(ProjectStatus.EN_REVISION)).isFalse();
        assertThat(ProjectStatus.RECHAZADO.permiteTransicionA(ProjectStatus.APROBADO)).isFalse();
    }

    /** Y el nivel superior sigue pudiendo hacer lo que cualquier administrador. */
    @Test
    void elNivelSuperiorConservaLasTransicionesDeAdministrador() {
        ProjectEntity proyecto = aprobado();

        proyecto.cambiarEstado(ProjectStatus.PUBLICADO, Actor.NIVEL_SUPERIOR);

        assertThat(proyecto.getStatus()).isEqualTo(ProjectStatus.PUBLICADO);
    }

    private static ProjectEntity aprobado() {
        ProjectEntity proyecto = ProjectEntity.crearBorrador("PRY-2026-0500", 9L);
        proyecto.cambiarEstado(ProjectStatus.ENVIADO, Actor.AUTOR);
        proyecto.cambiarEstado(ProjectStatus.APROBADO, Actor.ADMINISTRADOR);
        return proyecto;
    }
}
