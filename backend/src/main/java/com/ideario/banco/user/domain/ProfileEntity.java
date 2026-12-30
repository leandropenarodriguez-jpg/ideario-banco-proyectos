package com.ideario.banco.user.domain;

import com.ideario.banco.shared.domain.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.Objects;

/** Datos académicos del usuario (UC-01, ficha B). Uno por usuario. */
@Entity
@Table(name = "profiles")
public class ProfileEntity extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, unique = true)
    private Long userId;

    @Column(name = "municipality_id")
    private Long municipalityId;

    @Column(length = 255)
    private String institution;

    @Column(name = "academic_program", length = 255)
    private String academicProgram;

    @Column(name = "tutor_id")
    private Long tutorId;

    protected ProfileEntity() {
    }

    private ProfileEntity(Long userId) {
        this.userId = userId;
    }

    public static ProfileEntity crearPara(Long userId) {
        Objects.requireNonNull(userId, "userId");
        return new ProfileEntity(userId);
    }

    /** RF-006: el usuario actualiza su propio perfil; la propiedad la valida el servicio. */
    public void actualizar(Long municipalityId, String institution, String academicProgram) {
        this.municipalityId = municipalityId;
        this.institution = normalizar(institution);
        this.academicProgram = normalizar(academicProgram);
    }

    /** Vincula al estudiante con el profesor a cargo elegido al registrarse. */
    public void asignarTutor(Long tutorId) {
        this.tutorId = tutorId;
    }

    private static String normalizar(String valor) {
        if (valor == null) {
            return null;
        }
        String limpio = valor.strip();
        return limpio.isEmpty() ? null : limpio;
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getMunicipalityId() {
        return municipalityId;
    }

    public String getInstitution() {
        return institution;
    }

    public String getAcademicProgram() {
        return academicProgram;
    }

    public Long getTutorId() {
        return tutorId;
    }

    @Override
    public String toString() {
        return "ProfileEntity{id=" + id + ", userId=" + userId + "}";
    }
}
