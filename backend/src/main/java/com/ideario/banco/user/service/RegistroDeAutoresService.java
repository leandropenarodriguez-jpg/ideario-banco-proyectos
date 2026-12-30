package com.ideario.banco.user.service;

import com.ideario.banco.notification.domain.TipoNotificacion;
import com.ideario.banco.notification.service.NotificacionesDelUsuarioService;
import com.ideario.banco.shared.error.BusinessRuleViolationException;
import com.ideario.banco.shared.error.StateConflictException;
import com.ideario.banco.user.domain.AccountStatus;
import com.ideario.banco.user.domain.ProfileEntity;
import com.ideario.banco.user.domain.RoleName;
import com.ideario.banco.user.domain.UserConsentEntity;
import com.ideario.banco.user.domain.UserEntity;
import com.ideario.banco.user.domain.UserRoleEntity;
import com.ideario.banco.user.repository.ProfileRepository;
import com.ideario.banco.user.repository.RoleRepository;
import com.ideario.banco.user.repository.UserConsentRepository;
import com.ideario.banco.user.repository.UserRepository;
import com.ideario.banco.user.repository.UserRoleRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Alta pública de autores (UC-01, RF-001, RF-002).
 *
 * <p>No emite sesión: quien se registra entra después por {@code /auth/login}.
 * Devolver un token aquí convertiría el registro en una vía alterna de
 * autenticación, con su propia superficie de ataque y sin el control de tasa
 * del acceso.
 */
@Service
public class RegistroDeAutoresService {

    /** Versión vigente de los textos que el usuario acepta al registrarse. */
    public static final String VERSION_DE_TERMINOS = "terminos-v1";
    public static final String VERSION_DE_TRATAMIENTO = "tratamiento-datos-v1";

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final ProfileRepository profileRepository;
    private final UserConsentRepository userConsentRepository;
    private final PasswordEncoder passwordEncoder;
    private final NotificacionesDelUsuarioService notificacionesDelUsuario;

    public RegistroDeAutoresService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            UserRoleRepository userRoleRepository,
            ProfileRepository profileRepository,
            UserConsentRepository userConsentRepository,
            PasswordEncoder passwordEncoder,
            NotificacionesDelUsuarioService notificacionesDelUsuario) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.userRoleRepository = userRoleRepository;
        this.profileRepository = profileRepository;
        this.userConsentRepository = userConsentRepository;
        this.passwordEncoder = passwordEncoder;
        this.notificacionesDelUsuario = notificacionesDelUsuario;
    }

    /**
     * @param rol solo ESTUDIANTE o PROFESOR; {@code UserEntity.registrar} rechaza
     *            ADMINISTRADOR por RN-002 aunque llegara hasta aquí
     * @return la cuenta creada, que queda pendiente de aprobación si es profesor
     * @throws StateConflictException si el correo ya está registrado (RF-003)
     */
    @Transactional
    public UserEntity registrar(
            String nombre,
            String correo,
            String password,
            RoleName rol,
            String institucion,
            String programa,
            Long municipioId,
            boolean aceptaTerminos,
            boolean autorizaTratamiento) {
        return registrar(nombre, correo, password, rol, institucion, programa,
                municipioId, aceptaTerminos, autorizaTratamiento, null);
    }

    /**
     * @param rol solo ESTUDIANTE o PROFESOR; {@code UserEntity.registrar} rechaza
     *            ADMINISTRADOR por RN-002 aunque llegara hasta aquí
     * @param tutorId docente a cargo elegido por un estudiante (opcional si aún no hay docentes)
     * @return la cuenta creada, que queda pendiente de aprobación si es profesor
     * @throws StateConflictException si el correo ya está registrado (RF-003)
     */
    @Transactional
    public UserEntity registrar(
            String nombre,
            String correo,
            String password,
            RoleName rol,
            String institucion,
            String programa,
            Long municipioId,
            boolean aceptaTerminos,
            boolean autorizaTratamiento,
            Long tutorId) {

        // Sin las dos aceptaciones no hay alta: la autorización de tratamiento
        // es la base legal para guardar estos datos (Ley 1581).
        if (!aceptaTerminos || !autorizaTratamiento) {
            throw new BusinessRuleViolationException(
                    "Debe aceptar los términos y autorizar el tratamiento de datos para crear la cuenta");
        }

        Long tutorValidado = null;
        if (rol == RoleName.ESTUDIANTE && tutorId != null) {
            if (userRoleRepository.esProfesorVigente(tutorId).isEmpty()) {
                throw new BusinessRuleViolationException(
                        "El docente a cargo seleccionado no corresponde a un profesor activo y aprobado");
            }
            tutorValidado = tutorId;
        }

        String correoNormalizado = correo.strip();
        if (userRepository.existsByEmailIgnoreCase(correoNormalizado)) {
            throw correoDuplicado();
        }

        UserEntity usuario;
        try {
            usuario = userRepository.saveAndFlush(UserEntity.registrar(
                    correoNormalizado, nombre.strip(), passwordEncoder.encode(password), rol));
        } catch (DataIntegrityViolationException carrera) {
            // Dos altas simultáneas del mismo correo: la comprobación previa no
            // basta, la unicidad la garantiza el índice.
            throw correoDuplicado();
        }

        userRoleRepository.save(UserRoleEntity.asignar(
                usuario.getId(),
                roleRepository.findByName(rol)
                        .orElseThrow(() -> new IllegalStateException("Falta el rol " + rol))
                        .getId()));

        String institucionEfectiva = (institucion == null || institucion.isBlank())
                ? "Universidad del Magdalena"
                : institucion.strip();
        ProfileEntity perfil = ProfileEntity.crearPara(usuario.getId());
        perfil.actualizar(municipioId, institucionEfectiva, programa);
        perfil.asignarTutor(tutorValidado);
        profileRepository.save(perfil);

        // RN-008 y Planeación §19.7: queda constancia de qué versión aceptó.
        userConsentRepository.save(UserConsentEntity.otorgar(
                usuario.getId(), UserConsentEntity.Tipo.TERMINOS, VERSION_DE_TERMINOS));
        userConsentRepository.save(UserConsentEntity.otorgar(
                usuario.getId(), UserConsentEntity.Tipo.TRATAMIENTO_DATOS, VERSION_DE_TRATAMIENTO));

        // Solo si queda algo que resolver: el estudiante nace aprobado y avisar
        // de él sería ruido en la campana del administrador.
        if (usuario.getAccountStatus() == AccountStatus.PENDIENTE) {
            notificacionesDelUsuario.avisarSobreCuenta(
                    userRoleRepository.idsConRol(RoleName.ADMINISTRADOR),
                    TipoNotificacion.CUENTA_POR_APROBAR, usuario.getId());
        }

        return usuario;
    }

    /**
     * RF-003 obliga a informar que el correo ya existe, así que este es el único
     * punto del sistema que revela la existencia de una cuenta. Se compensa con
     * el control de tasa por IP sobre la ruta de registro.
     */
    private static StateConflictException correoDuplicado() {
        return new StateConflictException("Ya existe una cuenta con ese correo electrónico");
    }
}
