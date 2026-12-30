package com.ideario.banco.user.repository;

import com.ideario.banco.user.domain.RoleName;
import com.ideario.banco.user.domain.UserRoleEntity;
import com.ideario.banco.user.domain.UserRoleId;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRoleRepository extends JpaRepository<UserRoleEntity, UserRoleId> {

    String ADMINISTRADOR_VIGENTE = """
            SELECT cuenta.id
            FROM users cuenta
            JOIN user_roles asignacion ON asignacion.user_id = cuenta.id
            JOIN roles rol ON rol.id = asignacion.role_id
            WHERE cuenta.id = :userId
              AND cuenta.active
              AND cuenta.account_status = 'aprobada'
              AND cuenta.suspension = 'ninguna'
              AND rol.name = 'ADMINISTRADOR'
            """;

    String PROFESOR_VIGENTE = """
            SELECT cuenta.id
            FROM users cuenta
            JOIN user_roles asignacion ON asignacion.user_id = cuenta.id
            JOIN roles rol ON rol.id = asignacion.role_id
            WHERE cuenta.id = :userId
              AND cuenta.active
              AND cuenta.account_status = 'aprobada'
              AND cuenta.suspension = 'ninguna'
              AND rol.name = 'PROFESOR'
            """;

    @Query("""
            SELECT rol.name
            FROM UserRoleEntity asignacion, RoleEntity rol
            WHERE rol.id = asignacion.id.roleId
              AND asignacion.id.userId = :userId
            ORDER BY rol.name
            """)
    List<RoleName> rolesDe(@Param("userId") Long userId);

    /**
     * Comprobación de administrador vigente sin bloqueo de fila, para lecturas
     * en transacciones {@code readOnly = true} donde PostgreSQL prohíbe {@code FOR SHARE}.
     */
    @Query(value = ADMINISTRADOR_VIGENTE, nativeQuery = true)
    Optional<Long> esAdministradorVigente(@Param("userId") Long userId);

    /**
     * Permiso administrativo vigente, resuelto enteramente en la base. El
     * bloqueo compartido mantiene estables la cuenta y su asignación de rol
     * hasta que termine la operación que lo invoca. Una suspensión acota la
     * cuenta al uso expresamente permitido; nunca conserva poderes de revisión.
     */
    @Query(value = ADMINISTRADOR_VIGENTE + " FOR SHARE OF cuenta, asignacion", nativeQuery = true)
    Optional<Long> bloquearAdministradorVigente(@Param("userId") Long userId);

    /** Comprobación sin bloqueo de cuenta vigente con rol PROFESOR para lecturas readOnly. */
    @Query(value = PROFESOR_VIGENTE, nativeQuery = true)
    Optional<Long> esProfesorVigente(@Param("userId") Long userId);

    /** Revalida y estabiliza la cuenta del profesor antes de revisar proyectos de sus estudiantes. */
    @Query(value = PROFESOR_VIGENTE + " FOR SHARE OF cuenta, asignacion", nativeQuery = true)
    Optional<Long> bloquearProfesorVigente(@Param("userId") Long userId);

    /**
     * Cuenta que puede actuar como autor contra su rol vigente. El parámetro
     * separa dos políticas ya cerradas: {@code ENVIO} permite corregir lo
     * existente, pero no crear otra propuesta ni volver a enviarla. Mantener una
     * sola consulta evita que ambas puertas discrepen en actividad, aprobación,
     * rol o nivel superior.
     */
    @Query(value = """
            SELECT (rol.name IN ('ESTUDIANTE', 'PROFESOR')
                    OR (rol.name = 'ADMINISTRADOR' AND cuenta.superadmin))
            FROM users cuenta
            JOIN user_roles asignacion ON asignacion.user_id = cuenta.id
            JOIN roles rol ON rol.id = asignacion.role_id
            WHERE cuenta.id = :userId
              AND cuenta.active
              AND cuenta.account_status = 'aprobada'
              AND (cuenta.suspension = 'ninguna'
                   OR (:admiteSuspensionEnvio AND cuenta.suspension = 'envio'))
            ORDER BY rol.name
            LIMIT 1
            FOR SHARE OF cuenta, asignacion
            """, nativeQuery = true)
    Optional<Boolean> bloquearPermisoDeAutorVigente(
            @Param("userId") Long userId,
            @Param("admiteSuspensionEnvio") boolean admiteSuspensionEnvio);

    /**
     * Permiso de crear o enviar con exclusión por cuenta. Serializar aquí evita
     * que dos transacciones del mismo autor comprueben el mismo cupo y lo
     * consuman a la vez. La asignación también queda estable: retirar el rol en
     * paralelo debe esperar al cierre de una operación que ya lo revalidó.
     */
    @Query(value = """
            SELECT (rol.name IN ('ESTUDIANTE', 'PROFESOR')
                    OR (rol.name = 'ADMINISTRADOR' AND cuenta.superadmin))
            FROM users cuenta
            JOIN user_roles asignacion ON asignacion.user_id = cuenta.id
            JOIN roles rol ON rol.id = asignacion.role_id
            WHERE cuenta.id = :userId
              AND cuenta.active
              AND cuenta.account_status = 'aprobada'
              AND cuenta.suspension = 'ninguna'
            ORDER BY rol.name
            LIMIT 1
            FOR UPDATE OF cuenta, asignacion
            """, nativeQuery = true)
    Optional<Boolean> bloquearPermisoDeEnvioVigenteExclusivo(
            @Param("userId") Long userId);

    /**
     * Cuentas activas con un rol dado, para dirigirles un aviso.
     *
     * <p>Se excluyen las inactivas: notificar a una cuenta dada de baja llena
     * una bandeja que nadie va a abrir.
     */
    @Query("""
            SELECT asignacion.id.userId
            FROM UserRoleEntity asignacion
            JOIN RoleEntity rol ON rol.id = asignacion.id.roleId
            JOIN UserEntity usuario ON usuario.id = asignacion.id.userId
            WHERE rol.name = :rol AND usuario.active = true
            """)
    List<Long> idsConRol(@Param("rol") RoleName rol);

    /**
     * Quita todas las asignaciones del usuario. El disparador
     * {@code tg_user_roles_protege_marcado} impide que esto deje sin rol
     * ADMINISTRADOR a una cuenta de nivel superior, aunque el servicio ya lo
     * haya rechazado antes.
     */
    void deleteByIdUserId(Long userId);
}
