package com.ideario.banco.valuechain.service;

import com.ideario.banco.project.service.ProyectoService;
import com.ideario.banco.shared.error.SolicitudInvalidaException;
import com.ideario.banco.valuechain.domain.CadenaDeValor;
import com.ideario.banco.valuechain.domain.DatosDeCadenaParaRevision;
import com.ideario.banco.valuechain.domain.LimitesDeLaCadena;
import com.ideario.banco.valuechain.repository.CadenaDeValorRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lee y reemplaza la cadena de valor de un proyecto.
 *
 * <p><strong>Este servicio no verifica la cadena.</strong> No busca objetivos
 * huérfanos ni cardinalidades que no cuadren: eso es la revisión automática, y
 * mezclarlo aquí haría imposible saber si un fallo es del modelo o de la
 * comprobación. Lo único que exige es que lo que llega tenga sentido como
 * estructura —que las referencias apunten a algo y que quepa—, porque guardar un
 * grafo roto es guardar basura.
 */
@Service
public class CadenaDeValorService {

    private final CadenaDeValorRepository cadenas;
    private final ProyectoService proyectos;
    private final LimitesDeLaCadena limites;

    /**
     * Un solo constructor, y los topes no se inyectan: son una constante de
     * comportamiento sacada de los proyectos MGA reales, no configuración.
     * Ofrecerlos como perilla invitaría a subirlos hasta que dejaran de proteger.
     */
    public CadenaDeValorService(
            CadenaDeValorRepository cadenas, ProyectoService proyectos) {
        this.cadenas = cadenas;
        this.proyectos = proyectos;
        this.limites = LimitesDeLaCadena.porDefecto();
    }

    /**
     * La cadena de un proyecto.
     *
     * <p>Proyecto ajeno responde <strong>404</strong>, no 403: un 403 confirmaría
     * que existe, y eso ya es información que no le pertenece a quien pregunta.
     */
    @Transactional(readOnly = true)
    public CadenaDeValor leer(Long proyectoId, Long usuarioId) {
        proyectos.exigirAcceso(proyectoId, usuarioId);
        return cadenas.leerDe(proyectoId);
    }

    /**
     * Frontera escalar para la revisión que ya autorizó el proyecto.
     *
     * <p>No devuelve el agregado editable porque ese contrato oculta los IDs a
     * propósito. Esta lectura permanece interna al backend y el orquestador la
     * invoca solo después de {@link ProyectoService#exigirAcceso(Long, Long)};
     * ninguna capacidad consulta la base por su cuenta.
     */
    @Transactional(readOnly = true)
    public DatosDeCadenaParaRevision leerParaRevision(Long proyectoId) {
        return cadenas.leerParaRevision(proyectoId);
    }

    /**
     * Sustituye la cadena entera.
     *
     * <p>Toma <strong>el mismo cerrojo que la ficha</strong>: la cadena y el
     * estado del proyecto comparten invariantes, y sin el cerrojo común un envío
     * podría colarse entre la comprobación de que el proyecto es editable y la
     * escritura de la cadena. Sería la misma carrera que ya se cerró en los
     * adjuntos y en la declaración de ODS, y por el mismo sitio.
     *
     * <p>Y la comprobación de propiedad y de estado es la de siempre, no una
     * segunda escrita aquí: dos reglas de edición que se separan es el fallo que
     * llega el día que alguien cambia una de las dos.
     */
    @Transactional
    public CadenaDeValor reemplazar(Long proyectoId, Long autorId, CadenaDeValor cadena) {
        proyectos.bloquearParaEdicion(proyectoId, autorId);

        try {
            limites.exigirQueQuepa(cadena);
        } catch (IllegalArgumentException seSalioDeMadre) {
            throw new SolicitudInvalidaException(seSalioDeMadre.getMessage());
        }

        cadenas.reemplazar(proyectoId, cadena);

        // Solo si el autor declaró algo. Guardar una cadena vacía no es
        // «declarar la cadena»: es dejarla como estaba, y marcarlo haría que un
        // proyecto anterior al modelo pasara por uno que la rellenó y la borró.
        if (!cadena.estaVacia()) {
            cadenas.marcarCadenaDeclarada(proyectoId);
        }
        return cadenas.leerDe(proyectoId);
    }
}
