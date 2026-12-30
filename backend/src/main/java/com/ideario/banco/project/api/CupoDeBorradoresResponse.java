package com.ideario.banco.project.api;

import com.ideario.banco.project.service.ProyectoService.CupoDeBorradores;

/** Ocupación y límite de la bandeja privada de borradores. */
public record CupoDeBorradoresResponse(int borradores, int maximo) {

    public static CupoDeBorradoresResponse de(CupoDeBorradores cupo) {
        return new CupoDeBorradoresResponse(cupo.borradores(), cupo.maximo());
    }
}
