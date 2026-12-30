package com.ideario.banco.auth.api;

import com.ideario.banco.auth.service.SesionEmitida;

public record LoginResponse(String accessToken, String refreshToken, UsuarioResponse usuario) {

    public static LoginResponse de(SesionEmitida sesion) {
        return new LoginResponse(
                sesion.accessToken(),
                sesion.tokenDeRefresco(),
                UsuarioResponse.de(sesion.cuenta()));
    }

    @Override
    public String toString() {
        return "LoginResponse{usuario=" + usuario + "}";
    }
}
