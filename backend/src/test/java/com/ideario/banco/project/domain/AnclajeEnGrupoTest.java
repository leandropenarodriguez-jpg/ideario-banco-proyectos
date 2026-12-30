package com.ideario.banco.project.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/** Invariantes del anclaje del proyecto en su grupo académico (bloque 1.D). */
class AnclajeEnGrupoTest {

    private static final long AUTOR = 7L;
    private static final long GRUPO = 33L;

    @Test
    void unBorradorNaceSinGrupoYSeAncla() {
        ProjectEntity proyecto = ProjectEntity.crearBorrador("PRY-2026-0001", AUTOR);
        assertThat(proyecto.getGroupId()).isNull();

        proyecto.anclarEnGrupo(GRUPO);

        assertThat(proyecto.getGroupId()).isEqualTo(GRUPO);
    }

    @Test
    void elGrupoNoPuedeSerNulo() {
        ProjectEntity proyecto = ProjectEntity.crearBorrador("PRY-2026-0002", AUTOR);

        assertThatThrownBy(() -> proyecto.anclarEnGrupo(null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void elAnclajeNoSeRepite() {
        ProjectEntity proyecto = ProjectEntity.crearBorrador("PRY-2026-0003", AUTOR);
        proyecto.anclarEnGrupo(GRUPO);

        assertThatThrownBy(() -> proyecto.anclarEnGrupo(44L))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ya está anclado");
    }

    /** La procedencia de un proyecto ya enviado no se reescribe. */
    @Test
    void unProyectoEnviadoYaNoSePuedeAnclar() {
        ProjectEntity proyecto = ProjectEntity.crearBorrador("PRY-2026-0004", AUTOR);
        proyecto.cambiarEstado(ProjectStatus.ENVIADO, ProjectStatus.Actor.AUTOR);

        assertThatThrownBy(() -> proyecto.anclarEnGrupo(GRUPO))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("borrador");
    }
}
