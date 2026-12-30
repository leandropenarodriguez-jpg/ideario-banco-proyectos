package com.ideario.banco.project.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ideario.banco.review.domain.ProjectObservationEntity;
import com.ideario.banco.review.domain.ProjectReviewEntity;
import com.ideario.banco.review.domain.ReviewDecision;
import com.ideario.banco.user.domain.UserRoleEntity;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class LifecycleEntitiesTest {

    @Test
    void elHistorialRegistraLaTransicionConAutor() {
        ProjectStatusHistoryEntity registro = ProjectStatusHistoryEntity.registrar(
                148L, 7L, ProjectStatus.ENVIADO, ProjectStatus.APROBADO);

        assertThat(registro.getPreviousStatus()).isEqualTo(ProjectStatus.ENVIADO);
        assertThat(registro.getNewStatus()).isEqualTo(ProjectStatus.APROBADO);
        assertThat(registro.getChangedBy()).isEqualTo(7L);
    }

    @Test
    void elHistorialAdmiteElNacimientoDelBorradorYRechazaTransicionesNulas() {
        ProjectStatusHistoryEntity nacimiento = ProjectStatusHistoryEntity.registrar(
                148L, 21L, null, ProjectStatus.BORRADOR);
        assertThat(nacimiento.getPreviousStatus()).isNull();

        assertThatThrownBy(() -> ProjectStatusHistoryEntity.registrar(
                148L, 21L, ProjectStatus.ENVIADO, ProjectStatus.ENVIADO))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @EnumSource(ReviewDecision.class)
    void cadaDecisionDeRevisionLlevaAlEstadoQueDictaLaMaquina(ReviewDecision decision) {
        assertThat(ProjectStatus.ENVIADO.permiteTransicionA(decision.estadoResultante())).isTrue();
        assertThat(ReviewDecision.desdeValorPersistido(decision.valorPersistido())).isEqualTo(decision);
    }

    @Test
    void unaRevisionConservaRevisorFechaYDecision() {
        ProjectReviewEntity revision = ProjectReviewEntity.registrar(148L, 7L, ReviewDecision.DEVUELTO);

        assertThat(revision.getReviewerId()).isEqualTo(7L);
        assertThat(revision.getDecision()).isEqualTo(ReviewDecision.DEVUELTO);
        assertThat(revision.getReviewedAt()).isNotNull();
    }

    @Test
    void unaObservacionVaciaNoSeRegistra() {
        assertThatThrownBy(() -> ProjectObservationEntity.registrar(148L, 7L, "   "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void elConsentimientoExigeVersionYHabilitaPublicacion() {
        PublicationConsentEntity consentimiento =
                PublicationConsentEntity.otorgar(148L, 21L, "v1.0-2026");

        assertThat(consentimiento.habilitaPublicacion()).isTrue();
        assertThat(consentimiento.getConsentVersion()).isEqualTo("v1.0-2026");

        assertThatThrownBy(() -> PublicationConsentEntity.otorgar(148L, 21L, " "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void unAutorSinNombreNoSeVincula() {
        assertThatThrownBy(() -> ProjectAuthorEntity.vincular(148L, 21L, "", true))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void laAsignacionDeRolExigeAmbosIdentificadores() {
        UserRoleEntity asignacion = UserRoleEntity.asignar(21L, 2L);
        assertThat(asignacion.getId().getUserId()).isEqualTo(21L);
        assertThat(asignacion.getId().getRoleId()).isEqualTo(2L);

        assertThatThrownBy(() -> UserRoleEntity.asignar(21L, null))
                .isInstanceOf(NullPointerException.class);
    }
}
