package com.ideario.banco.shared.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Lectura del usuario en curso a partir del token ya verificado.
 *
 * <p>Es el único origen admitido de la identidad: el rol y el identificador se
 * toman de la firma, nunca de un campo del cuerpo o de una cabecera que envíe
 * el cliente.
 */
public final class UsuarioAutenticado {

    public static final String CLAIM_ROL = "rol";
    public static final String CLAIM_NOMBRE = "nombre";

    private UsuarioAutenticado() {
    }

    public static Long idActual() {
        Jwt token = tokenActual();
        return token == null ? null : Long.valueOf(token.getSubject());
    }

    /**
     * Para decidir <em>qué se ve</em>, no <em>qué se permite</em>: quien autoriza
     * es {@code @PreAuthorize} y, en los recursos ajenos, la consulta por dueño.
     * Aquí solo se distingue si la lectura debe abarcar proyectos de terceros.
     */
    public static boolean esAdministrador() {
        Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
        return autenticacion != null && autenticacion.getAuthorities().stream()
                .anyMatch(autoridad -> "ROLE_ADMINISTRADOR".equals(autoridad.getAuthority()));
    }

    public static Jwt tokenActual() {
        Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacion == null || !(autenticacion.getPrincipal() instanceof Jwt token)) {
            return null;
        }
        return token;
    }
}
