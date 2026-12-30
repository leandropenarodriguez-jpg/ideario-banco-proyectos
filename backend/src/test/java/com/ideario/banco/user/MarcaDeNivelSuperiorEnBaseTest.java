package com.ideario.banco.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ideario.banco.support.IntegracionApiTest;
import com.ideario.banco.user.domain.RoleName;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;

/**
 * La marca de nivel superior la restringe la <em>base de datos</em>, no solo el
 * código. Si mañana alguien escribe un servicio nuevo que la manipule, o entra
 * por consola, estas reglas siguen en pie.
 */
class MarcaDeNivelSuperiorEnBaseTest extends IntegracionApiTest {

    private static final String PASSWORD = "Adm1n.Ideario2026";

    private long estudianteId;
    private long profesorId;
    private long administradorId;

    @BeforeEach
    void prepararDatos() {
        datos.limpiar();
        estudianteId = datos.crearUsuario(
                "est@unimagdalena.edu.co", "Est", PASSWORD, RoleName.ESTUDIANTE, true, "aprobada");
        profesorId = datos.crearUsuario(
                "pro@unimagdalena.edu.co", "Pro", PASSWORD, RoleName.PROFESOR, true, "aprobada");
        administradorId = datos.crearUsuario(
                "adm@unimagdalena.edu.co", "Adm", PASSWORD, RoleName.ADMINISTRADOR, true, "aprobada");
    }

    @Test
    void unEstudianteNoPuedeLlevarLaMarca() {
        assertThatThrownBy(() -> marcar(estudianteId))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("ADMINISTRADOR");

        assertThat(esNivelSuperior(estudianteId)).isFalse();
    }

    @Test
    void unProfesorTampoco() {
        assertThatThrownBy(() -> marcar(profesorId)).isInstanceOf(DataAccessException.class);
        assertThat(esNivelSuperior(profesorId)).isFalse();
    }

    @Test
    void unAdministradorSi() {
        marcar(administradorId);
        assertThat(esNivelSuperior(administradorId)).isTrue();
    }

    /**
     * El hueco que cierra el segundo disparador: marcar al administrador y
     * degradarlo después dejaría a un estudiante con el privilegio máximo.
     */
    @Test
    void noSeLePuedeQuitarElRolAUnaCuentaMarcada() {
        marcar(administradorId);

        assertThatThrownBy(() -> jdbcTemplate.update(
                "DELETE FROM user_roles WHERE user_id = ?", administradorId))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("nivel superior");

        assertThat(esNivelSuperior(administradorId)).isTrue();
    }

    /** Una marca sin fecha no es auditable, así que no es representable. */
    @Test
    void laMarcaExigeFechaDeConcesion() {
        assertThatThrownBy(() -> jdbcTemplate.update(
                "UPDATE users SET superadmin = TRUE WHERE id = ?", administradorId))
                .isInstanceOf(DataAccessException.class);
    }

    private void marcar(long usuarioId) {
        jdbcTemplate.update("""
                UPDATE users SET superadmin = TRUE, superadmin_granted_by = ?,
                                 superadmin_granted_at = CURRENT_TIMESTAMP
                WHERE id = ?
                """, usuarioId, usuarioId);
    }

    private boolean esNivelSuperior(long usuarioId) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject(
                "SELECT superadmin FROM users WHERE id = ?", Boolean.class, usuarioId));
    }
}
