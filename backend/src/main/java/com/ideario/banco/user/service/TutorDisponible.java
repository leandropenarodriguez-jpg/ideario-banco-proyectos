package com.ideario.banco.user.service;

/**
 * Profesor disponible para ser elegido como tutor/revisor de un proyecto.
 *
 * <p>No expone correo ni estado de cuenta (RN-010): solo la identidad académica
 * mínima para que un estudiante elija a su profesor tutor.
 */
public record TutorDisponible(
        Long id,
        String nombre,
        String institucion,
        String programa) {
}
