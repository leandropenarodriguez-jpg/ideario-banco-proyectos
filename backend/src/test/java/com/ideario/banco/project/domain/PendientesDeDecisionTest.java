package com.ideario.banco.project.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** RN-012: qué estados cuentan contra el tope de propuestas simultáneas. */
class PendientesDeDecisionTest {

    @Test
    void soloEnviadoYEnRevisionEsperanDecision() {
        assertThat(ProjectStatus.ENVIADO.esPendienteDeDecision()).isTrue();
        assertThat(ProjectStatus.EN_REVISION.esPendienteDeDecision()).isTrue();
    }

    /** El devuelto lo tiene el autor; los demás ya se decidieron o no han salido. */
    @Test
    void losDemasEstadosNoEsperanDecision() {
        assertThat(ProjectStatus.BORRADOR.esPendienteDeDecision()).isFalse();
        assertThat(ProjectStatus.DEVUELTO.esPendienteDeDecision()).isFalse();
        assertThat(ProjectStatus.APROBADO.esPendienteDeDecision()).isFalse();
        assertThat(ProjectStatus.RECHAZADO.esPendienteDeDecision()).isFalse();
        assertThat(ProjectStatus.PUBLICADO.esPendienteDeDecision()).isFalse();
        assertThat(ProjectStatus.ARCHIVADO.esPendienteDeDecision()).isFalse();
    }

    @Test
    void elConjuntoCoincideConElPredicadoYEsInmutable() {
        for (ProjectStatus estado : ProjectStatus.values()) {
            assertThat(ProjectStatus.pendientesDeDecision().contains(estado))
                    .isEqualTo(estado.esPendienteDeDecision());
        }
        org.assertj.core.api.Assertions
                .assertThatThrownBy(() -> ProjectStatus.pendientesDeDecision()
                        .add(ProjectStatus.BORRADOR))
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
