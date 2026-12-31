package com.ideario.banco.user.service;

import com.ideario.banco.shared.error.BusinessRuleViolationException;
import com.ideario.banco.shared.error.DomainAccessDeniedException;
import com.ideario.banco.shared.error.ResourceNotFoundException;
import com.ideario.banco.user.domain.AccountAuditLogEntity;
import com.ideario.banco.shared.error.StateConflictException;
import com.ideario.banco.user.domain.AccountAuditLogEntity.Accion;
import com.ideario.banco.user.domain.AccountStatus;
import com.ideario.banco.user.domain.ProfileEntity;
import com.ideario.banco.user.domain.RoleName;
import com.ideario.banco.user.domain.SuspensionCuenta;
import com.ideario.banco.user.domain.UserEntity;
import com.ideario.banco.user.domain.UserRoleEntity;
import com.ideario.banco.user.repository.AccountAuditLogRepository;
import com.ideario.banco.user.repository.DirectorioDeCuentasRepository;
import com.ideario.banco.user.repository.FilaDeCuenta;
import com.ideario.banco.user.repository.ProfileRepository;
import com.ideario.banco.user.repository.RoleRepository;
import com.ideario.banco.user.repository.UserRepository;
import com.ideario.banco.user.repository.UserRoleRepository;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Operaciones sobre cuentas reservadas al administrador de nivel superior.
 *
 * <p>La autorización se comprueba <strong>por identidad, no por rol</strong>.
 * El {@code @PreAuthorize} del controlador solo garantiza que quien llama es
 * ADMINISTRADOR; que además lleve la marca, y que el objetivo no la lleve, se
 * decide aquí cargando ambas filas. Un administrador operando sobre otro
 * administrador de su mismo nivel es escalada horizontal (OWASP API1, BOLA
 * sobre la cuenta): tiene la función, pero no ese objeto.
 *
 * <p>El actor llega siempre como parámetro desde el token ya verificado; ningún
 * método lo lee del cuerpo de la petición (OWASP API5, «diputado confundido»).
 */
@Service
public class GestionDeCuentasService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final ProfileRepository profileRepository;
    private final AccountAuditLogRepository auditoriaRepository;
    private final DirectorioDeCuentasRepository directorioRepository;
    private final org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;

    public GestionDeCuentasService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            UserRoleRepository userRoleRepository,
            ProfileRepository profileRepository,
            AccountAuditLogRepository auditoriaRepository,
            DirectorioDeCuentasRepository directorioRepository,
            org.springframework.security.crypto.password.PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.userRoleRepository = userRoleRepository;
        this.profileRepository = profileRepository;
        this.auditoriaRepository = auditoriaRepository;
        this.directorioRepository = directorioRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Directorio de cuentas. Exclusivo del nivel superior: la lista completa de
     * usuarios con su estado es justo lo que sirve para elegir un objetivo.
     *
     * <p>La proyección no incluye el hash; ver {@link FilaDeCuenta}.
     */
    @Transactional(readOnly = true)
    public Page<FilaDeCuenta> listar(
            Long actorId, String rol, String estadoCuenta, String suspension,
            String texto, Pageable paginacion) {

        exigirNivelSuperior(actorId);
        List<FilaDeCuenta> filas = directorioRepository.buscar(
                rol, estadoCuenta, suspension, texto,
                paginacion.getPageSize(), (int) paginacion.getOffset());
        return new PageImpl<>(filas, paginacion,
                directorioRepository.contar(rol, estadoCuenta, suspension, texto));
    }

    /**
     * Cambia el rol de una cuenta normal, sin aprobación de nadie.
     *
     * <p>Cambiar el rol no otorga la marca de nivel superior: esa no se concede
     * desde la aplicación por ningún camino.
     */
    @Transactional
    public UserEntity cambiarRol(Long actorId, Long objetivoId, RoleName nuevoRol) {
        UserEntity objetivo = objetivoIntervenible(actorId, objetivoId);

        RoleName rolActual = rolDe(objetivoId);
        if (rolActual == nuevoRol) {
            throw new BusinessRuleViolationException(
                    "La cuenta ya tiene el rol " + nuevoRol);
        }

        userRoleRepository.deleteByIdUserId(objetivoId);
        userRoleRepository.flush();
        userRoleRepository.save(UserRoleEntity.asignar(
                objetivoId,
                roleRepository.findByName(nuevoRol)
                        .orElseThrow(() -> new IllegalStateException("Falta el rol " + nuevoRol))
                        .getId()));

        registrar(actorId, objetivoId, Accion.CAMBIO_DE_ROL,
                "De " + rolActual + " a " + nuevoRol);
        return objetivo;
    }

    /**
     * Aplica o levanta una suspensión. Es distinta de {@code active}: aquella es
     * la baja lógica y esta una medida de moderación reversible.
     *
     * @param motivo obligatorio; queda en la bitácora
     */
    @Transactional
    public UserEntity cambiarSuspension(
            Long actorId, Long objetivoId, SuspensionCuenta grado, String motivo) {

        if (motivo == null || motivo.isBlank()) {
            throw new BusinessRuleViolationException(
                    "La suspensión exige un motivo escrito");
        }
        UserEntity objetivo = objetivoIntervenible(actorId, objetivoId);
        objetivo.cambiarSuspension(grado);

        registrar(actorId, objetivoId, Accion.deSuspension(grado), motivo);
        return objetivo;
    }

    /**
     * Resuelve una cuenta pendiente de aprobación (RF-007, RF-008).
     *
     * <p>A diferencia del resto de este servicio, basta con ser administrador:
     * aprobar profesores es trabajo corriente de administración, no una
     * operación sobre los privilegios de nadie. Por eso no pasa por
     * {@code exigirNivelSuperior}.
     *
     * <p>La doble resolución la impide {@link UserEntity}; aquí solo se traduce
     * a un conflicto de estado, que es lo que el cliente necesita distinguir.
     */
    @Transactional
    public UserEntity resolverCuenta(Long actorId, Long objetivoId, boolean aprobar) {
        if (userRoleRepository.bloquearAdministradorVigente(actorId).isEmpty()) {
            throw new DomainAccessDeniedException(
                    "La cuenta no tiene permiso administrativo vigente");
        }
        UserEntity objetivo = userRepository.findById(objetivoId)
                .orElseThrow(() -> new ResourceNotFoundException("La cuenta no existe"));

        if (objetivo.getAccountStatus() != AccountStatus.PENDIENTE) {
            throw new StateConflictException(
                    "La cuenta ya fue resuelta: " + objetivo.getAccountStatus().valorPersistido());
        }

        if (aprobar) {
            objetivo.aprobarCuenta(actorId);
        } else {
            objetivo.rechazarCuenta(actorId);
        }

        registrar(actorId, objetivoId,
                aprobar ? Accion.CUENTA_APROBADA : Accion.CUENTA_RECHAZADA,
                aprobar ? "Cuenta aprobada" : "Cuenta rechazada");
        return objetivo;
    }

    /**
     * Registra y aprueba directamente a un docente oficial de la Universidad del
     * Magdalena para que aparezca de inmediato en el selector de docentes a cargo.
     */
    @Transactional
    public UserEntity registrarDocente(
            Long actorId, String nombre, String correo, String password, String programa) {
        exigirNivelSuperior(actorId);

        String correoNormalizado = correo.strip();
        if (userRepository.existsByEmailIgnoreCase(correoNormalizado)) {
            throw new StateConflictException("Ya existe una cuenta registrada con ese correo");
        }

        UserEntity usuario = UserEntity.registrar(
                correoNormalizado,
                nombre.strip(),
                passwordEncoder.encode(password),
                RoleName.PROFESOR);
        usuario.aprobarCuenta(actorId);
        try {
            usuario = userRepository.saveAndFlush(usuario);
        } catch (DataIntegrityViolationException carrera) {
            throw new StateConflictException("Ya existe una cuenta registrada con ese correo");
        }

        Long rolId = roleRepository.findByName(RoleName.PROFESOR)
                .orElseThrow(() -> new IllegalStateException("Falta el rol PROFESOR"))
                .getId();
        userRoleRepository.save(UserRoleEntity.asignar(usuario.getId(), rolId));

        ProfileEntity perfil = ProfileEntity.crearPara(usuario.getId());
        perfil.actualizar(null, "Universidad del Magdalena", programa);
        profileRepository.save(perfil);

        registrar(actorId, usuario.getId(), Accion.CUENTA_APROBADA, "Alta directa de docente");
        return usuario;
    }

    /**
     * Carga el objetivo y aplica las tres barreras, en este orden.
     *
     * <p>El 404 para una cuenta inexistente y el 403 para una protegida son
     * deliberadamente distintos: aquí no hay nada que enumerar —solo un nivel
     * superior llega a este punto y ya conoce a los otros dos—, y confundir
     * ambos casos haría indiagnosticable un error de operación.
     */
    private UserEntity objetivoIntervenible(Long actorId, Long objetivoId) {
        exigirNivelSuperior(actorId);

        if (actorId.equals(objetivoId)) {
            throw new DomainAccessDeniedException(
                    "Una cuenta de nivel superior no puede modificarse a sí misma");
        }

        UserEntity objetivo = userRepository.findById(objetivoId)
                .orElseThrow(() -> new ResourceNotFoundException("La cuenta no existe"));

        // Escalada horizontal: se comprueba la marca del objetivo, no su rol.
        if (objetivo.esNivelSuperior()) {
            throw new DomainAccessDeniedException(
                    "Una cuenta de nivel superior no puede ser modificada por otra");
        }
        return objetivo;
    }

    /**
     * Nivel superior <em>y</em> contraseña recién confirmada.
     *
     * <p>Lo usan las operaciones que no pueden ocurrir por descuido con una
     * sesión abierta y desatendida: la carga masiva de taxonomía y, ahora,
     * encender el modo automático del análisis. Entregar decisiones a una
     * máquina no puede quedar a un clic de distancia.
     *
     * <p>La respuesta es la misma tanto si la contraseña falla como si la marca
     * falta: quien no debería estar aquí no aprende cuál de las dos cosas le
     * sobra.
     */
    @Transactional(readOnly = true)
    public void exigirNivelSuperiorReautenticado(Long actorId, String password) {
        UserEntity actor = userRepository.findById(actorId)
                .orElseThrow(() -> new DomainAccessDeniedException(
                        "Esta operación exige reautenticación"));

        boolean autorizado = actor.puedeAutenticarse()
                && actor.esNivelSuperior()
                && password != null
                && passwordEncoder.matches(password, actor.getPasswordHash());

        if (!autorizado) {
            throw new DomainAccessDeniedException(
                    "Esta operación es exclusiva del administrador de nivel superior "
                            + "y exige confirmar la contraseña");
        }
    }

    /**
     * La marca se lee de la fila del actor, jamás de una autoridad del token: el
     * token dice el rol, y el rol de un nivel superior es ADMINISTRADOR como el
     * de cualquier otro.
     */
    private void exigirNivelSuperior(Long actorId) {
        boolean marcado = userRepository.findById(actorId)
                .filter(UserEntity::puedeAutenticarse)
                .map(UserEntity::esNivelSuperior)
                .orElse(false);
        if (!marcado) {
            throw new DomainAccessDeniedException(
                    "Esta operación es exclusiva del administrador de nivel superior");
        }
    }

    private RoleName rolDe(Long usuarioId) {
        return userRoleRepository.rolesDe(usuarioId).stream().findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "El usuario " + usuarioId + " no tiene rol asignado"));
    }

    private void registrar(Long actorId, Long objetivoId, Accion accion, String detalle) {
        auditoriaRepository.save(
                AccountAuditLogEntity.registrar(actorId, objetivoId, accion, detalle));
    }
}
