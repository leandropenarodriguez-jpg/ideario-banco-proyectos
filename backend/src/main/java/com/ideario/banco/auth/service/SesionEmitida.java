package com.ideario.banco.auth.service;

import com.ideario.banco.user.service.CuentaAutenticable;

/** Resultado de un inicio de sesión o de una rotación de refresco. */
public record SesionEmitida(String accessToken, String tokenDeRefresco, CuentaAutenticable cuenta) {

    /** Ningún token puede acabar en un log. */
    @Override
    public String toString() {
        return "SesionEmitida{cuenta=" + cuenta + "}";
    }
}
