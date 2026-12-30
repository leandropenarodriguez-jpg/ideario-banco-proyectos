package com.ideario.banco.user.domain;

import com.ideario.banco.shared.domain.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "users")
public class UserEntity extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 320)
    private String email;

    @Column(name = "full_name", nullable = false, length = 255)
    private String fullName;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(nullable = false)
    private boolean active = true;

    @Convert(converter = AccountStatusConverter.class)
    @Column(name = "account_status", nullable = false, length = 20)
    private AccountStatus accountStatus = AccountStatus.PENDIENTE;

    @Column(name = "approved_by")
    private Long approvedBy;

    @Column(name = "approved_at")
    private Instant approvedAt;

    /**
     * Marca de nivel superior. <strong>No hay método para otorgarla ni para
     * retirarla</strong>, y es deliberado: se concede solo desde un script
     * ejecutado por quien tiene acceso al servidor. Si existiera un camino en el
     * código, ese camino sería el objetivo de cualquier ataque contra el
     * sistema; al no existir, escalar exige comprometer el servidor, no una
     * sesión.
     */
    @Column(nullable = false)
    private boolean superadmin = false;

    @Column(name = "superadmin_granted_by")
    private Long superadminGrantedBy;

    @Column(name = "superadmin_granted_at")
    private Instant superadminGrantedAt;

    @Convert(converter = SuspensionCuentaConverter.class)
    @Column(nullable = false, length = 20)
    private SuspensionCuenta suspension = SuspensionCuenta.NINGUNA;

    protected UserEntity() {
    }

    private UserEntity(String email, String fullName, String passwordHash, AccountStatus accountStatus) {
        this.email = Objects.requireNonNull(email, "email");
        this.fullName = Objects.requireNonNull(fullName, "fullName");
        this.passwordHash = Objects.requireNonNull(passwordHash, "passwordHash");
        this.accountStatus = Objects.requireNonNull(accountStatus, "accountStatus");
        this.active = true;
        if (accountStatus != AccountStatus.PENDIENTE) {
            this.approvedAt = Instant.now();
        }
    }

    /**
     * Alta desde el registro público. El estado inicial de la cuenta lo decide
     * el rol solicitado (RF-002): el profesor queda pendiente de aprobación.
     *
     * @param passwordHash contraseña ya cifrada; esta entidad nunca cifra ni
     *                     recibe la contraseña en claro
     */
    public static UserEntity registrar(String email, String fullName, String passwordHash, RoleName rol) {
        if (!rol.esAsignableEnRegistroPublico()) {
            throw new IllegalArgumentException("RN-002: el rol " + rol + " no se asigna en el registro público");
        }
        return new UserEntity(email, fullName, passwordHash, rol.estadoInicialDeCuenta());
    }

    /** RN-001 y RF-002: cuenta activa, aprobada y sin suspensión total. */
    public boolean puedeAutenticarse() {
        return active && accountStatus.permiteAutenticacion() && suspension.permiteAutenticacion();
    }

    /** Una suspensión de envío deja entrar y consultar, pero no proponer. */
    public boolean puedeEnviarProyectos() {
        return puedeAutenticarse() && suspension.permiteEnviarProyectos();
    }

    /**
     * Si la cuenta lleva la marca de propietario del software. La respuesta sale
     * de la fila, nunca de nada que envíe el cliente.
     */
    public boolean esNivelSuperior() {
        return superadmin;
    }

    /**
     * Aplica o levanta una suspensión.
     *
     * <p>La entidad no decide <em>quién</em> puede suspender a quién —eso es del
     * servicio, que lo comprueba por identidad—, pero sí impide el caso que
     * ninguna comprobación externa debería poder saltarse: una cuenta de nivel
     * superior no se suspende nunca, ni siquiera a sí misma.
     *
     * @throws IllegalStateException si la cuenta es de nivel superior
     */
    public void cambiarSuspension(SuspensionCuenta grado) {
        Objects.requireNonNull(grado, "grado");
        if (superadmin) {
            throw new IllegalStateException(
                    "Una cuenta de nivel superior no se puede suspender");
        }
        this.suspension = grado;
    }

    public void aprobarCuenta(Long administradorId) {
        resolverCuenta(AccountStatus.APROBADA, administradorId);
    }

    public void rechazarCuenta(Long administradorId) {
        resolverCuenta(AccountStatus.RECHAZADA, administradorId);
    }

    private void resolverCuenta(AccountStatus resolucion, Long administradorId) {
        if (accountStatus != AccountStatus.PENDIENTE) {
            throw new IllegalStateException("La cuenta ya fue resuelta: " + accountStatus);
        }
        this.accountStatus = resolucion;
        this.approvedBy = Objects.requireNonNull(administradorId, "administradorId");
        this.approvedAt = Instant.now();
    }

    public void desactivar() {
        this.active = false;
    }

    public void activar() {
        this.active = true;
    }

    public void cambiarPasswordHash(String nuevoPasswordHash) {
        this.passwordHash = Objects.requireNonNull(nuevoPasswordHash, "nuevoPasswordHash");
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getFullName() {
        return fullName;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public boolean isActive() {
        return active;
    }

    public AccountStatus getAccountStatus() {
        return accountStatus;
    }

    public Long getApprovedBy() {
        return approvedBy;
    }

    public Instant getApprovedAt() {
        return approvedAt;
    }

    public SuspensionCuenta getSuspension() {
        return suspension;
    }

    public Long getSuperadminGrantedBy() {
        return superadminGrantedBy;
    }

    public Instant getSuperadminGrantedAt() {
        return superadminGrantedAt;
    }

    /** Sin correo ni hash: esta representación acaba en logs y trazas. */
    @Override
    public String toString() {
        return "UserEntity{id=" + id + ", accountStatus=" + accountStatus + ", active=" + active + "}";
    }
}
