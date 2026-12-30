package com.ideario.banco.notification.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.ideario.banco.notification.service.AvisoDeEsperaExcesiva;
import com.ideario.banco.support.IntegracionApiTest;
import com.ideario.banco.user.domain.RoleName;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * El aviso de lo que lleva parado demasiado (bloque 2.C).
 *
 * <p>Es el único aviso del bloque que no puede salir de una transición: nadie
 * hace nada, y precisamente por eso hay que avisar. Que el tiempo pase no es un
 * evento.
 *
 * <p>El instante se inyecta en vez de esperar quince días, y lo que más importa
 * comprobar aquí no es que avise, sino que <strong>no repita</strong>: la tarea
 * corre a diario y un aviso que reaparece cada mañana es la forma más rápida de
 * que se deje de mirar la campana.
 */
class AvisoDeEsperaExcesivaTest extends IntegracionApiTest {

    private static final String PASSWORD = "Adm1n.Ideario2026";
    private static final String ADMIN = "adriana.castro@unimagdalena.edu.co";
    private static final String AUTOR = "laura.meza@unimagdalena.edu.co";

    @Autowired
    private AvisoDeEsperaExcesiva aviso;

    private long adminId;
    private long autorId;

    @BeforeEach
    void prepararDatos() {
        datos.limpiar();
        adminId = datos.crearUsuario(
                ADMIN, "Adriana Castro", PASSWORD, RoleName.ADMINISTRADOR, true, "aprobada");
        autorId = datos.crearUsuario(
                AUTOR, "Laura Meza", PASSWORD, RoleName.ESTUDIANTE, true, "aprobada");
    }

    @Test
    void avisaDeLoQueLlevaParadoMasDelPlazo() {
        // 20 días esperando: por encima de los 15 con los que la bandeja lo
        // pinta como parado.
        long paradoId = datos.crearProyecto("PRY-2026-0001", "Lleva parado", autorId, "enviado", 20);

        assertThat(aviso.avisarDeLoParado(Instant.now())).isOne();
        assertThat(avisos(adminId, paradoId)).isOne();
    }

    @Test
    void noAvisaDeLoQueTodaviaEstaEnPlazo() {
        long recienteId = datos.crearProyecto("PRY-2026-0002", "Reciente", autorId, "enviado", 3);

        assertThat(aviso.avisarDeLoParado(Instant.now())).isZero();
        assertThat(avisos(adminId, recienteId)).isZero();
    }

    @Test
    void noRepiteElAvisoAlDiaSiguiente() {
        // Lo que de verdad hay que comprobar: la tarea corre a diario y el
        // proyecto sigue parado. Sin la comprobación de «ya avisado», mañana
        // habría otro aviso, y otro pasado.
        datos.crearProyecto("PRY-2026-0001", "Lleva parado", autorId, "enviado", 20);

        assertThat(aviso.avisarDeLoParado(Instant.now())).isOne();
        assertThat(aviso.avisarDeLoParado(Instant.now().plus(Duration.ofDays(1)))).isZero();
        assertThat(aviso.avisarDeLoParado(Instant.now().plus(Duration.ofDays(30)))).isZero();

        assertThat(contar("SELECT COUNT(*) FROM user_notifications WHERE type = 'espera_excesiva'"))
                .isOne();
    }

    @Test
    void tomarloParaRevisarNoReiniciaLaEspera() {
        // La antigüedad se cuenta desde el primer envío. Que un administrador lo
        // abra no le devuelve el tiempo al autor, y si reiniciara el reloj
        // bastaría con tocar el proyecto para que no avisara nunca.
        long proyectoId = datos.crearProyecto(
                "PRY-2026-0001", "Abierto pero parado", autorId, "en_revision", 20);

        assertThat(aviso.avisarDeLoParado(Instant.now())).isOne();
        assertThat(avisos(adminId, proyectoId)).isOne();
    }

    @Test
    void loQueYaSeDecidioNoGeneraAviso() {
        datos.crearProyecto("PRY-2026-0001", "Ya resuelto", autorId, "aprobado", 40);

        assertThat(aviso.avisarDeLoParado(Instant.now())).isZero();
    }

    @Test
    void elAvisoEsParaElAdministradorYNoParaElAutor() {
        long proyectoId = datos.crearProyecto("PRY-2026-0001", "Parado", autorId, "enviado", 20);

        aviso.avisarDeLoParado(Instant.now());

        assertThat(avisos(adminId, proyectoId)).isOne();
        assertThat(avisos(autorId, proyectoId)).isZero();
    }

    private int avisos(long destinatarioId, long proyectoId) {
        return contar("SELECT COUNT(*) FROM user_notifications WHERE recipient_id = "
                + destinatarioId + " AND project_id = " + proyectoId
                + " AND type = 'espera_excesiva'");
    }

    private int contar(String consulta) {
        Integer total = jdbcTemplate.queryForObject(consulta, Integer.class);
        return total == null ? 0 : total;
    }
}
