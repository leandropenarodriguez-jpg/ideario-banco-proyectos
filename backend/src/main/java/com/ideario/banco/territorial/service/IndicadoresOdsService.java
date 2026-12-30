package com.ideario.banco.territorial.service;

import com.ideario.banco.territorial.api.RespuestasTerritoriales;
import com.ideario.banco.territorial.domain.AgrupacionOds;
import com.ideario.banco.territorial.repository.FiltroTerritorial;
import com.ideario.banco.territorial.repository.IndicadoresOdsRepository;
import com.ideario.banco.territorial.repository.ProyeccionIndicadoresOds;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class IndicadoresOdsService {

    private static final RespuestasTerritoriales.CriterioIndicador CRITERIO =
            new RespuestasTerritoriales.CriterioIndicador(
                    "proyectos_con_contribucion_ods_validada",
                    "Cuenta proyectos distintos por ODS. Solo suma la versión vigente "
                            + "validada completamente dentro del flujo de revisión o publicación; "
                            + "no ajusta por población ni por número de universidades.");

    private final IndicadoresOdsRepository repositorio;
    private final AlcanceTerritorialService alcanceService;

    public IndicadoresOdsService(
            IndicadoresOdsRepository repositorio,
            AlcanceTerritorialService alcanceService) {
        this.repositorio = repositorio;
        this.alcanceService = alcanceService;
    }

    @Transactional(readOnly = true)
    public RespuestasTerritoriales.Indicadores consultar(
            AgrupacionOds agrupacion,
            FiltroTerritorial filtro,
            Short numeroOds,
            int pagina,
            int tamano) {
        var alcance = alcanceService.actual();
        ProyeccionIndicadoresOds.Cobertura cobertura = repositorio.cobertura(alcance, filtro);
        long total = repositorio.totalGrupos(agrupacion, alcance, filtro, numeroOds);
        List<ProyeccionIndicadoresOds.Fila> filas = repositorio.indicadores(
                agrupacion, alcance, filtro, numeroOds, tamano, (long) pagina * tamano);

        return new RespuestasTerritoriales.Indicadores(
                CRITERIO,
                new RespuestasTerritoriales.CoberturaOds(
                        cobertura.proyectosVisibles(), cobertura.sinDeclaracion(),
                        cobertura.declaradoSinValidar(), cobertura.validado()),
                agrupar(filas, agrupacion),
                RespuestasTerritoriales.Pagina.de(pagina, tamano, total));
    }

    private static List<RespuestasTerritoriales.Indicador> agrupar(
            List<ProyeccionIndicadoresOds.Fila> filas, AgrupacionOds agrupacion) {
        Map<String, IndicadorMutable> porGrupo = new LinkedHashMap<>();
        for (ProyeccionIndicadoresOds.Fila fila : filas) {
            IndicadorMutable grupo = porGrupo.computeIfAbsent(
                    fila.grupoId(), ignorado -> new IndicadorMutable(
                            RespuestasTerritoriales.grupo(
                                    agrupacion, fila.grupoId(), fila.grupoNombre(),
                                    fila.latitud(), fila.longitud()),
                            fila.proyectosUnicos()));
            if (fila.numeroOds() != null) {
                grupo.ods.add(new RespuestasTerritoriales.OdsIndicador(
                        fila.numeroOds(), fila.nombreOds(), fila.colorOds(),
                        fila.proyectosOds(), fila.principales(),
                        fila.proyectosOds() - fila.principales(),
                        fila.originadosEnSugerenciaAutomatica()));
            }
        }
        return porGrupo.values().stream().map(IndicadorMutable::inmutable).toList();
    }

    private static final class IndicadorMutable {
        private final RespuestasTerritoriales.GrupoIndicador grupo;
        private final long proyectosUnicos;
        private final List<RespuestasTerritoriales.OdsIndicador> ods = new ArrayList<>();

        private IndicadorMutable(
                RespuestasTerritoriales.GrupoIndicador grupo, long proyectosUnicos) {
            this.grupo = grupo;
            this.proyectosUnicos = proyectosUnicos;
        }

        private RespuestasTerritoriales.Indicador inmutable() {
            return new RespuestasTerritoriales.Indicador(
                    grupo, proyectosUnicos, List.copyOf(ods));
        }
    }
}
