package com.ideario.banco.geo.service;

import com.ideario.banco.geo.api.ArbolTerritorialResponse;
import com.ideario.banco.geo.domain.DepartmentEntity;
import com.ideario.banco.geo.domain.MunicipalityEntity;
import com.ideario.banco.geo.repository.DepartmentRepository;
import com.ideario.banco.geo.repository.MunicipalityRepository;
import com.ideario.banco.geo.repository.RegionRepository;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Arma el árbol territorial completo para el filtro de zona.
 *
 * <p>Tres consultas y el armado en memoria, no una consulta con dos uniones: el
 * catálogo entero son seis regiones, ocho departamentos y menos de doscientos
 * municipios, y así cada nivel llega ordenado por su propio criterio sin que el
 * orden de un nivel arrastre al siguiente.
 */
@Service
public class TerritorioService {

    private final RegionRepository regionRepository;
    private final DepartmentRepository departmentRepository;
    private final MunicipalityRepository municipalityRepository;

    public TerritorioService(
            RegionRepository regionRepository,
            DepartmentRepository departmentRepository,
            MunicipalityRepository municipalityRepository) {
        this.regionRepository = regionRepository;
        this.departmentRepository = departmentRepository;
        this.municipalityRepository = municipalityRepository;
    }

    /** El árbol entero. Es geografía oficial: no cambia entre peticiones. */
    @Transactional(readOnly = true)
    public ArbolTerritorialResponse arbol() {
        Map<Long, List<MunicipalityEntity>> municipiosPorDepartamento =
                municipalityRepository.findAll(Sort.by("name", "id")).stream()
                        .collect(Collectors.groupingBy(MunicipalityEntity::getDepartmentId));

        Map<Long, List<DepartmentEntity>> departamentosPorRegion =
                departmentRepository.findAllByOrderByNameAsc().stream()
                        .collect(Collectors.groupingBy(DepartmentEntity::getRegionId));

        List<ArbolTerritorialResponse.Region> regiones =
                regionRepository.findAllByOrderByDisplayOrderAsc().stream()
                        .map(region -> new ArbolTerritorialResponse.Region(
                                region.getId(),
                                region.getName(),
                                region.getSlug(),
                                region.isEnabled(),
                                departamentos(
                                        departamentosPorRegion.getOrDefault(region.getId(), List.of()),
                                        municipiosPorDepartamento)))
                        .toList();

        return new ArbolTerritorialResponse(regiones);
    }

    /**
     * Traduce el recorte de zona a los municipios que abarca, porque el proyecto
     * solo guarda su municipio: el departamento y la región se deducen de él.
     *
     * <p>Devuelve vacío cuando <em>no hay recorte</em>, que no es lo mismo que un
     * recorte sin municipios. Una región todavía cerrada no tiene departamentos:
     * filtrar por ella debe dar cero proyectos, no todos. Si esto devolviera una
     * lista vacía en los dos casos, elegir la Amazonía enseñaría el catálogo
     * entero.
     *
     * <p>El nivel más fino manda: dado un municipio, el departamento y la región
     * que lo acompañen ya no añaden nada.
     */
    @Transactional(readOnly = true)
    public Optional<List<Long>> municipiosDelRecorte(
            Long regionId, Long departamentoId, Long municipioId) {
        if (municipioId != null) {
            return Optional.of(List.of(municipioId));
        }
        if (departamentoId != null) {
            return Optional.of(municipiosDe(List.of(departamentoId)));
        }
        if (regionId != null) {
            List<Long> departamentos = departmentRepository.findAllByOrderByNameAsc().stream()
                    .filter(departamento -> regionId.equals(departamento.getRegionId()))
                    .map(DepartmentEntity::getId)
                    .toList();
            return Optional.of(departamentos.isEmpty() ? List.of() : municipiosDe(departamentos));
        }
        return Optional.empty();
    }

    private List<Long> municipiosDe(List<Long> departamentos) {
        return municipalityRepository.findByDepartmentIdIn(departamentos).stream()
                .map(MunicipalityEntity::getId)
                .toList();
    }

    private List<ArbolTerritorialResponse.Departamento> departamentos(
            List<DepartmentEntity> departamentos,
            Map<Long, List<MunicipalityEntity>> municipiosPorDepartamento) {
        return departamentos.stream()
                .sorted(Comparator.comparing(DepartmentEntity::getName))
                .map(departamento -> new ArbolTerritorialResponse.Departamento(
                        departamento.getId(),
                        departamento.getName(),
                        departamento.getDaneCode(),
                        municipiosPorDepartamento
                                .getOrDefault(departamento.getId(), List.of())
                                .stream()
                                .map(municipio -> new ArbolTerritorialResponse.Municipio(
                                        municipio.getId(),
                                        municipio.getName(),
                                        municipio.getDaneCode()))
                                .toList()))
                .toList();
    }
}
