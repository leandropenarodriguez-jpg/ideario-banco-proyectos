package com.ideario.banco.geo.service;

import com.ideario.banco.geo.domain.MunicipalityEntity;
import com.ideario.banco.geo.repository.MunicipalityRepository;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Puerta de entrada del módulo `geo` para los demás módulos. */
@Service
public class MunicipioService {

    private final MunicipalityRepository municipalityRepository;

    public MunicipioService(MunicipalityRepository municipalityRepository) {
        this.municipalityRepository = municipalityRepository;
    }

    /** Catálogo para selectores; la geografía es de solo lectura. */
    @Transactional(readOnly = true)
    public Page<MunicipalityEntity> listar(Pageable paginacion) {
        return municipalityRepository.findAll(paginacion);
    }

    /** Identificadores por código DANE; los códigos inexistentes no aparecen. */
    @Transactional(readOnly = true)
    public Map<String, Long> idsPorCodigoDane(Collection<String> codigosDane) {
        return municipalityRepository.findByDaneCodeIn(codigosDane).stream()
                .collect(Collectors.toMap(
                        MunicipalityEntity::getDaneCode, MunicipalityEntity::getId));
    }

    /**
     * Códigos DANE por identificador; los identificadores inexistentes no
     * aparecen.
     *
     * <p>Es el inverso de {@link #idsPorCodigoDane} y existe porque la
     * geometría municipal se une por <strong>código DANE</strong> —la única
     * clave estable entre nuestro catálogo y el archivo del DANE— mientras que
     * las ubicaciones de un proyecto guardan el identificador de la fila.
     *
     * <p>Va en lote y no de uno en uno a propósito: quien comprueba la
     * coherencia territorial de un proyecto tiene todas sus ubicaciones a la
     * vez, y preguntarlas por separado sería una consulta por ubicación.
     */
    @Transactional(readOnly = true)
    public Map<Long, String> codigosDanePorId(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Map.of();
        }
        return municipalityRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(
                        MunicipalityEntity::getId, MunicipalityEntity::getDaneCode));
    }

    /**
     * Cuáles de estos identificadores no existen en el catálogo.
     *
     * <p>Devuelve los que faltan y no un booleano por cada uno porque quien
     * pregunta necesita <strong>decir cuáles</strong> en el error: «el municipio
     * 9999 no existe» se puede corregir, «alguna ubicación es inválida» obliga a
     * probar una por una.
     *
     * <p>Existe aquí y no en el módulo de proyectos porque el catálogo
     * territorial es suyo: `project` no puede importar `MunicipalityEntity`
     * —AGENTS.md §3— y preguntarlo por servicio es el cruce permitido.
     */
    @Transactional(readOnly = true)
    public List<Long> idsInexistentes(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        Set<Long> existentes = municipalityRepository.findAllById(ids).stream()
                .map(MunicipalityEntity::getId)
                .collect(Collectors.toSet());
        return ids.stream().distinct().filter(id -> !existentes.contains(id)).toList();
    }
}
