package com.ideario.banco.user.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class UserEntityTest {

    private static final String HASH = "$2a$12$hashDePruebaNoEsUnaContrasenaReal";

    @Test
    void elEstudianteQuedaAprobadoAlRegistrarse() {
        UserEntity estudiante = UserEntity.registrar(
                "laura@unimagdalena.edu.co", "Laura Meza", HASH, RoleName.ESTUDIANTE);

        assertThat(estudiante.getAccountStatus()).isEqualTo(AccountStatus.APROBADA);
        assertThat(estudiante.puedeAutenticarse()).isTrue();
        assertThat(estudiante.getApprovedBy()).isNull();
        assertThat(estudiante.getApprovedAt()).isNotNull();
    }

    @Test
    void elProfesorQuedaPendienteYNoPuedeAutenticarse() {
        UserEntity profesor = UserEntity.registrar(
                "andres@unimagdalena.edu.co", "Andrés Pabón", HASH, RoleName.PROFESOR);

        assertThat(profesor.getAccountStatus()).isEqualTo(AccountStatus.PENDIENTE);
        assertThat(profesor.puedeAutenticarse()).isFalse();
        assertThat(profesor.getApprovedAt()).isNull();
    }

    @Test
    void elAdministradorNoSeAsignaDesdeElRegistroPublico() {
        assertThatThrownBy(() -> UserEntity.registrar(
                "atacante@example.com", "Atacante", HASH, RoleName.ADMINISTRADOR))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("RN-002");
    }

    @Test
    void laAprobacionDelProfesorConservaAutorYFecha() {
        UserEntity profesor = UserEntity.registrar(
                "andres@unimagdalena.edu.co", "Andrés Pabón", HASH, RoleName.PROFESOR);

        profesor.aprobarCuenta(7L);

        assertThat(profesor.getAccountStatus()).isEqualTo(AccountStatus.APROBADA);
        assertThat(profesor.getApprovedBy()).isEqualTo(7L);
        assertThat(profesor.getApprovedAt()).isNotNull();
        assertThat(profesor.puedeAutenticarse()).isTrue();
    }

    @Test
    void unaCuentaResueltaNoSeVuelveAResolver() {
        UserEntity profesor = UserEntity.registrar(
                "andres@unimagdalena.edu.co", "Andrés Pabón", HASH, RoleName.PROFESOR);
        profesor.rechazarCuenta(7L);

        assertThatThrownBy(() -> profesor.aprobarCuenta(9L))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void desactivarImpideAutenticarseAunqueLaCuentaEsteAprobada() {
        UserEntity estudiante = UserEntity.registrar(
                "laura@unimagdalena.edu.co", "Laura Meza", HASH, RoleName.ESTUDIANTE);

        estudiante.desactivar();

        assertThat(estudiante.getAccountStatus()).isEqualTo(AccountStatus.APROBADA);
        assertThat(estudiante.puedeAutenticarse()).isFalse();
    }

    @Test
    void laRepresentacionTextualNoFiltraCorreoNiHash() {
        UserEntity estudiante = UserEntity.registrar(
                "laura@unimagdalena.edu.co", "Laura Meza", HASH, RoleName.ESTUDIANTE);

        assertThat(estudiante.toString())
                .doesNotContain("laura@unimagdalena.edu.co")
                .doesNotContain(HASH);
    }
}
