package com.ideario.banco.project.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ideario.banco.project.domain.ProjectStatus.Actor;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class ProjectStatusTest {

    @Test
    void elAutorEnviaElBorradorYReenviaElDevuelto() {
        assertThat(ProjectStatus.BORRADOR.actorAutorizadoPara(ProjectStatus.ENVIADO)).contains(Actor.AUTOR);
        assertThat(ProjectStatus.DEVUELTO.actorAutorizadoPara(ProjectStatus.ENVIADO)).contains(Actor.AUTOR);
    }

    @Test
    void soloElAdministradorDecideSobreUnProyectoEnviado() {
        assertThat(ProjectStatus.ENVIADO.actorAutorizadoPara(ProjectStatus.APROBADO)).contains(Actor.ADMINISTRADOR);
        assertThat(ProjectStatus.ENVIADO.actorAutorizadoPara(ProjectStatus.RECHAZADO)).contains(Actor.ADMINISTRADOR);
        assertThat(ProjectStatus.ENVIADO.actorAutorizadoPara(ProjectStatus.DEVUELTO)).contains(Actor.ADMINISTRADOR);
    }

    @Test
    void laRevisionPreviaEsOpcional() {
        assertThat(ProjectStatus.ENVIADO.permiteTransicionA(ProjectStatus.EN_REVISION)).isTrue();
        assertThat(ProjectStatus.ENVIADO.permiteTransicionA(ProjectStatus.APROBADO)).isTrue();
    }

    @Test
    void soloUnAprobadoSePublicaYSeRetiraDeVueltaAAprobado() {
        assertThat(ProjectStatus.APROBADO.permiteTransicionA(ProjectStatus.PUBLICADO)).isTrue();
        assertThat(ProjectStatus.PUBLICADO.permiteTransicionA(ProjectStatus.APROBADO)).isTrue();

        Arrays.stream(ProjectStatus.values())
                .filter(estado -> estado != ProjectStatus.APROBADO)
                .forEach(estado -> assertThat(estado.permiteTransicionA(ProjectStatus.PUBLICADO))
                        .as("%s no debería poder publicar", estado)
                        .isFalse());
    }

    @ParameterizedTest
    @EnumSource(value = ProjectStatus.class, names = "ARCHIVADO", mode = EnumSource.Mode.EXCLUDE)
    void cualquierEstadoPuedeArchivarse(ProjectStatus estado) {
        assertThat(estado.actorAutorizadoPara(ProjectStatus.ARCHIVADO)).contains(Actor.ADMINISTRADOR);
    }

    @Test
    void elArchivadoEsTerminalYNoSeRestaura() {
        assertThat(ProjectStatus.ARCHIVADO.esTerminal()).isTrue();
        assertThat(ProjectStatus.ARCHIVADO.transicionesPermitidas()).isEmpty();
    }

    @Test
    void elRechazadoSoloAdmiteArchivarse() {
        assertThat(ProjectStatus.RECHAZADO.transicionesPermitidas())
                .containsExactly(ProjectStatus.ARCHIVADO);
    }

    @ParameterizedTest
    @EnumSource(ProjectStatus.class)
    void soloElBorradorYElDevueltoAdmitenEdicionDelAutor(ProjectStatus estado) {
        boolean esperado = estado == ProjectStatus.BORRADOR || estado == ProjectStatus.DEVUELTO;
        assertThat(estado.admiteEdicionDelAutor()).isEqualTo(esperado);
        assertThat(estado.puedeArchivarsePorAutor()).isEqualTo(esperado);
    }

    @ParameterizedTest
    @EnumSource(ProjectStatus.class)
    void elValorPersistidoCoincideConElCheckDeLaBaseDeDatos(ProjectStatus estado) {
        assertThat(estado.valorPersistido()).isEqualTo(estado.name().toLowerCase());
        assertThat(ProjectStatus.desdeValorPersistido(estado.valorPersistido())).isEqualTo(estado);
    }

    @Test
    void unValorDesconocidoNoSeConvierteEnEstado() {
        assertThatThrownBy(() -> ProjectStatus.desdeValorPersistido("eliminado"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void soloElPublicadoSeExponeEnElRepositorioPublico() {
        Arrays.stream(ProjectStatus.values()).forEach(estado ->
                assertThat(estado.esVisibleEnRepositorioPublico())
                        .isEqualTo(estado == ProjectStatus.PUBLICADO));
    }
}
