package com.ideario.banco.territorial.service;

import com.ideario.banco.shared.security.UsuarioAutenticado;
import com.ideario.banco.territorial.domain.AlcanceTerritorial;
import com.ideario.banco.user.domain.RoleName;
import com.ideario.banco.user.service.CuentaService;
import org.springframework.stereotype.Service;

/** Resuelve privilegios desde la cuenta vigente; el rol del JWT no autoriza lecturas. */
@Service
public class AlcanceTerritorialService {

    private final CuentaService cuentaService;

    public AlcanceTerritorialService(CuentaService cuentaService) {
        this.cuentaService = cuentaService;
    }

    public AlcanceTerritorial actual() {
        Long actorId = UsuarioAutenticado.idActual();
        if (actorId == null) {
            return AlcanceTerritorial.publico();
        }
        return cuentaService.buscarPorId(actorId)
                .filter(cuenta -> cuenta.puedeAutenticarse())
                .map(cuenta -> switch (cuenta.rol()) {
                    case ADMINISTRADOR -> AlcanceTerritorial.administrador(actorId);
                    case PROFESOR -> AlcanceTerritorial.profesor(actorId);
                    case ESTUDIANTE -> AlcanceTerritorial.autor(actorId);
                })
                .orElseGet(AlcanceTerritorial::publico);
    }
}
