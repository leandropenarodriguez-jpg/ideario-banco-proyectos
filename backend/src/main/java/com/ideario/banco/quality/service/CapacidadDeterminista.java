package com.ideario.banco.quality.service;

import com.ideario.banco.quality.domain.Capacidad;
import com.ideario.banco.quality.domain.Hallazgo;
import com.ideario.banco.quality.domain.ProyectoParaRevision;
import java.util.List;

/** Puerto común de las comprobaciones gratuitas que no llaman al motor de IA. */
public interface CapacidadDeterminista {

    Capacidad capacidad();

    List<Hallazgo> revisar(ProyectoParaRevision proyecto);
}
