package com.ideario.banco.ods.api;

import com.ideario.banco.ods.service.ConsultaDeOdsService;
import com.ideario.banco.ods.service.VistaDeDeclaracionOds;
import java.time.Instant;
import java.util.List;

public final class RespuestasDeOds {

    private RespuestasDeOds() {
    }

    public record Ods(short numero, String nombre, String color) {

        public static Ods de(ConsultaDeOdsService.OdsDelCatalogo ods) {
            return new Ods(ods.numero(), ods.nombre(), ods.color());
        }
    }

    public record Declaracion(
            Long declaracionId,
            Integer version,
            boolean requiereDeclaracion,
            Long declaradaPorId,
            Instant declaradaEl,
            String estadoValidacion,
            Long validadaPorId,
            String validadaPor,
            Instant validadaEl,
            String via,
            List<Contribucion> contribuciones) {

        public static Declaracion de(VistaDeDeclaracionOds vista) {
            return new Declaracion(
                    vista.declaracionId(), vista.version(), vista.requiereDeclaracion(),
                    vista.declaradaPorId(), vista.declaradaEl(),
                    vista.estadoValidacion().valor(), vista.validadaPorId(),
                    vista.validadaPor(), vista.validadaEl(), vista.via(),
                    vista.contribuciones().stream().map(Contribucion::de).toList());
        }
    }

    public record Contribucion(
            Long id,
            short numeroOds,
            String nombreOds,
            String color,
            boolean principal,
            String contribucion,
            boolean automatica,
            Long analisisId,
            String estadoValidacion,
            String observacion) {

        private static Contribucion de(VistaDeDeclaracionOds.Contribucion fila) {
            return new Contribucion(
                    fila.id(), fila.numeroOds(), fila.nombreOds(), fila.color(),
                    fila.principal(), fila.contribucion(), fila.automatica(), fila.analisisId(),
                    fila.estadoValidacion().valor(), fila.observacion());
        }
    }
}
