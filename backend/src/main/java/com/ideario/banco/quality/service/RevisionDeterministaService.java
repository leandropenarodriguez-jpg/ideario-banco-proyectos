package com.ideario.banco.quality.service;

import com.ideario.banco.quality.domain.Capacidad;
import com.ideario.banco.project.service.DatosDeProyectoParaRevision;
import com.ideario.banco.quality.domain.ProyectoParaRevision;
import com.ideario.banco.quality.domain.ResultadoDeRevision;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** Autoriza, carga la fotografía y ejecuta las comprobaciones deterministas. */
@Service
public class RevisionDeterministaService {

    private final CargadorDeProyectoParaRevision cargador;
    private final RevisorDeterminista revisor;

    public RevisionDeterministaService(
            CargadorDeProyectoParaRevision cargador,
            RevisorDeterminista revisor) {
        this.cargador = cargador;
        this.revisor = revisor;
    }

    @Transactional(isolation = Isolation.REPEATABLE_READ, readOnly = true)
    public ResultadoDeRevision revisar(Long proyectoId, Long usuarioId) {
        DatosDeProyectoParaRevision datos =
                cargador.cargarDatosDelProyecto(proyectoId, usuarioId);
        List<Capacidad> permitidas = revisor.capacidadesRegistradas();
        ProyectoParaRevision proyecto = cargador.completar(datos, permitidas);
        return revisor.revisar(proyecto, permitidas);
    }
}
