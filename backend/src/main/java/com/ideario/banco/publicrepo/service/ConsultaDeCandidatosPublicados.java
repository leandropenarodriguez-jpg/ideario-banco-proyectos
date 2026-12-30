package com.ideario.banco.publicrepo.service;

import com.ideario.banco.publicrepo.repository.RepositorioPublicoRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Frontera de lectura para comparar un proyecto sin abrir datos privados. */
@Service
public class ConsultaDeCandidatosPublicados {

    /**
     * La comparación fina ocurre después sobre esta muestra acotada; permitir
     * que crezca con el banco convertiría una ayuda instantánea en una descarga
     * encubierta del repositorio.
     */
    static final int MAXIMO_CANDIDATOS = 50;

    /**
     * Un solapamiento menor es ruido, no una ayuda: compartir solo «sistema»
     * con un título largo no justifica interrumpir al autor. Es parte explícita
     * del algoritmo y queda pendiente calibrarla con corpus real, no se presenta
     * como una probabilidad ni como un veredicto.
     */
    static final int PORCENTAJE_MINIMO_INFORMATIVO = 25;

    private final RepositorioPublicoRepository repositorio;

    public ConsultaDeCandidatosPublicados(RepositorioPublicoRepository repositorio) {
        this.repositorio = repositorio;
    }

    @Transactional(readOnly = true)
    public List<CandidatoPublicado> para(long proyectoId, String titulo) {
        if (titulo == null || titulo.isBlank()) {
            return List.of();
        }

        return repositorio.candidatosPublicados(
                        proyectoId,
                        titulo,
                        PORCENTAJE_MINIMO_INFORMATIVO,
                        MAXIMO_CANDIDATOS)
                .stream()
                .map(candidato -> new CandidatoPublicado(
                        candidato.codigo(),
                        candidato.titulo(),
                        "/repositorio/" + candidato.codigo(),
                        candidato.porcentajeParecido()))
                .toList();
    }
}
