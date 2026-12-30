package com.ideario.banco.territorial.domain;

/** Alcance ya resuelto contra la fila vigente de la cuenta. */
public record AlcanceTerritorial(Tipo tipo, Long actorId) {

    public enum Tipo {
        PUBLICO,
        AUTOR,
        ADMINISTRADOR
    }

    public static AlcanceTerritorial publico() {
        return new AlcanceTerritorial(Tipo.PUBLICO, null);
    }

    public static AlcanceTerritorial autor(long actorId) {
        return new AlcanceTerritorial(Tipo.AUTOR, actorId);
    }

    public static AlcanceTerritorial administrador(long actorId) {
        return new AlcanceTerritorial(Tipo.ADMINISTRADOR, actorId);
    }
}
