package com.ideario.banco.user.service;

import com.ideario.banco.user.domain.ProfileEntity;
import com.ideario.banco.user.domain.RoleName;
import com.ideario.banco.user.domain.UserEntity;
import com.ideario.banco.user.repository.DirectorioDeCuentasRepository;
import com.ideario.banco.user.repository.ProfileRepository;
import com.ideario.banco.user.repository.UserRepository;
import com.ideario.banco.user.repository.UserRoleRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Puerta de entrada del módulo `user` para los demás módulos. */
@Service
public class CuentaService {

    private final UserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final DirectorioDeCuentasRepository directorioRepository;
    private final ProfileRepository profileRepository;

    public CuentaService(
            UserRepository userRepository,
            UserRoleRepository userRoleRepository,
            DirectorioDeCuentasRepository directorioRepository,
            ProfileRepository profileRepository) {
        this.userRepository = userRepository;
        this.userRoleRepository = userRoleRepository;
        this.directorioRepository = directorioRepository;
        this.profileRepository = profileRepository;
    }

    @Transactional(readOnly = true)
    public Optional<CuentaAutenticable> buscarPorCorreo(String correo) {
        return userRepository.findByEmailIgnoreCase(correo).map(this::comoCuenta);
    }

    @Transactional(readOnly = true)
    public Optional<CuentaAutenticable> buscarPorId(Long id) {
        return userRepository.findById(id).map(this::comoCuenta);
    }

    /**
     * Cuentas activas con un rol, para dirigirles un aviso de trabajo que no es
     * de nadie en particular: lo que entra a la bandeja o una cuenta por
     * resolver. Cruza la frontera como identificadores, no como entidades.
     */
    @Transactional(readOnly = true)
    public List<Long> idsConRol(RoleName rol) {
        return userRoleRepository.idsConRol(rol);
    }

    /**
     * Los propietarios del software, para dirigirles los avisos que solo a ellos
     * les tocan: una decisión que aún se puede revertir, o una autoaprobación
     * registrada. Cruza la frontera como identificadores, no como entidades.
     */
    @Transactional(readOnly = true)
    public List<Long> idsDeNivelSuperior() {
        return userRepository.idsDeNivelSuperior();
    }

    /**
     * Puerta para otros módulos: si la cuenta lleva la marca de propietario del
     * software. Se lee de la fila, jamás de una autoridad del token: el rol de
     * un nivel superior es ADMINISTRADOR como el de cualquier otro.
     */
    @Transactional(readOnly = true)
    public boolean esNivelSuperior(Long usuarioId) {
        return userRepository.findById(usuarioId)
                .map(UserEntity::esNivelSuperior)
                .orElse(false);
    }

    /**
     * Revalida el permiso administrativo contra la base sin bloquear filas, para
     * consultas {@code readOnly = true} donde PostgreSQL rechaza {@code FOR SHARE}.
     */
    @Transactional(readOnly = true)
    public boolean esAdministradorVigente(Long usuarioId) {
        return userRoleRepository.esAdministradorVigente(usuarioId).isPresent();
    }

    /**
     * Autoriza una operación administrativa contra la fila vigente, nunca
     * contra el rol que viajó en el token. El bloqueo evita que una baja,
     * suspensión o retirada de rol se cruce con la escritura autorizada.
     */
    @Transactional
    public boolean bloquearAdministradorVigente(Long usuarioId) {
        return userRoleRepository.bloquearAdministradorVigente(usuarioId).isPresent();
    }

    /** Comprobación sin bloqueo de cuenta vigente con rol PROFESOR para lecturas readOnly. */
    @Transactional(readOnly = true)
    public boolean esProfesorVigente(Long usuarioId) {
        return userRoleRepository.esProfesorVigente(usuarioId).isPresent();
    }

    /** Revalida y estabiliza la cuenta del profesor antes de revisar proyectos de sus estudiantes. */
    @Transactional
    public boolean bloquearProfesorVigente(Long usuarioId) {
        return userRoleRepository.bloquearProfesorVigente(usuarioId).isPresent();
    }

    /** Listado seguro de profesores vigentes disponibles como tutores (sin correo). */
    @Transactional(readOnly = true)
    public List<TutorDisponible> profesoresVigentes() {
        return directorioRepository.listarProfesoresVigentes();
    }

    /** Docente a cargo elegido por el estudiante en su perfil al registrarse. */
    @Transactional(readOnly = true)
    public Optional<Long> tutorDelPerfil(Long usuarioId) {
        return profileRepository.findByUserId(usuarioId)
                .map(ProfileEntity::getTutorId);
    }

    /**
     * Revalida y estabiliza la cuenta antes de corregir una propuesta. Una
     * suspensión de envío conserva esta facultad; la total no. {@code false}
     * representa una cuenta vigente cuyo rol actual no puede ser autor.
     */
    @Transactional
    public Optional<Boolean> bloquearPermisoDeAutorVigente(Long usuarioId) {
        return userRoleRepository.bloquearPermisoDeAutorVigente(usuarioId, true);
    }

    /** Crear o enviar queda cerrado también para la suspensión de envío. */
    @Transactional
    public Optional<Boolean> bloquearPermisoDeEnvioVigente(Long usuarioId) {
        return userRoleRepository.bloquearPermisoDeAutorVigente(usuarioId, false);
    }

    /**
     * Revalida el permiso de crear o enviar y serializa esas operaciones por
     * cuenta para que sus comprobaciones de cupo no compitan entre sí.
     */
    @Transactional
    public Optional<Boolean> bloquearPermisoDeEnvioVigenteExclusivo(Long usuarioId) {
        return userRoleRepository.bloquearPermisoDeEnvioVigenteExclusivo(usuarioId);
    }

    private CuentaAutenticable comoCuenta(UserEntity usuario) {
        return new CuentaAutenticable(
                usuario.getId(),
                usuario.getFullName(),
                usuario.getEmail(),
                usuario.getPasswordHash(),
                rolDe(usuario.getId()),
                usuario.puedeAutenticarse(),
                usuario.esNivelSuperior(),
                profileRepository.findByUserId(usuario.getId())
                        .map(ProfileEntity::getTutorId)
                        .orElse(null));
    }

    /**
     * El esquema admite varias filas en `user_roles`, pero el contrato de la API
     * expone un rol único. Mientras no exista una regla de precedencia acordada
     * se toma el primero por orden alfabético —determinista— y se deja
     * constancia de que la ambigüedad está abierta.
     */
    private RoleName rolDe(Long usuarioId) {
        List<RoleName> roles = userRoleRepository.rolesDe(usuarioId);
        if (roles.isEmpty()) {
            throw new IllegalStateException("El usuario " + usuarioId + " no tiene rol asignado");
        }
        return roles.getFirst();
    }
}
