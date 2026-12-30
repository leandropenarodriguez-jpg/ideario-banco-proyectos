package com.ideario.banco.analysis.service;

import com.ideario.banco.analysis.domain.AttachmentExtractedTextEntity;
import com.ideario.banco.analysis.domain.FaseDelAnalisis;
import com.ideario.banco.analysis.repository.AttachmentExtractedTextRepository;
import com.ideario.banco.attachment.domain.AttachmentEntity;
import com.ideario.banco.attachment.repository.AttachmentRepository;
import com.ideario.banco.shared.storage.AlmacenamientoObjetos;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reúne el texto de los adjuntos de un proyecto, extrayéndolo una sola vez.
 *
 * <p>La extracción se paga por adjunto y se guarda: reanalizar un proyecto no
 * vuelve a procesar los documentos, que es la parte cara y la que toca
 * contenido hostil. También se guarda lo que <em>no</em> se pudo analizar, con
 * su motivo; si no, cada reanálisis reintentaría leer el mismo escaneo.
 */
@Service
public class TextoDelProyectoService {

    private static final Logger LOGGER = LoggerFactory.getLogger(TextoDelProyectoService.class);

    private final AttachmentRepository attachmentRepository;
    private final AttachmentExtractedTextRepository textoRepository;
    private final AlmacenamientoObjetos almacenamiento;
    private final ExtractorDeTexto extractor;
    private final AperturaSeguraDeComprimidos apertura;
    private final LimitesDeExtraccion limites;

    public TextoDelProyectoService(
            AttachmentRepository attachmentRepository,
            AttachmentExtractedTextRepository textoRepository,
            AlmacenamientoObjetos almacenamiento,
            ExtractorDeTexto extractor,
            LimitesDeExtraccion limites) {
        this.attachmentRepository = attachmentRepository;
        this.textoRepository = textoRepository;
        this.almacenamiento = almacenamiento;
        this.extractor = extractor;
        this.limites = limites;
        this.apertura = new AperturaSeguraDeComprimidos(limites);
    }

    /**
     * Texto de todos los adjuntos vivos del proyecto, en orden estable.
     *
     * <p>Cada documento llega identificado por su nombre para que un hallazgo
     * pueda citarlo. Sin esa identificación no habría trazabilidad y el
     * verificador de citas no tendría contra qué comprobar.
     */
    public List<DocumentoAnalizable> de(Long proyectoId) {
        return de(proyectoId, ProgresoDeAnalisis.NINGUNO);
    }

    /**
     * Lo mismo, anotando por qué documento va.
     *
     * <p><strong>Este método ya no es transaccional, y es deliberado.</strong>
     * Antes lo era y se unía a la transacción del ejecutor, que además envuelve
     * las llamadas HTTP al proveedor: una conexión del pool quedaba retenida los
     * minutos enteros que dura un análisis, y una docena simultáneos agotaban
     * HikariCP —justo la caída de disponibilidad que el diseño asíncrono decía
     * evitar—.
     *
     * <p>Ahora cada documento guarda su caché en su propia transacción corta
     * ({@link #textoDe}). Eso además es lo correcto por sí solo: si el análisis
     * se cae al quinto adjunto, los cuatro primeros ya no hay que volver a
     * extraerlos.
     */
    public List<DocumentoAnalizable> de(Long proyectoId, ProgresoDeAnalisis progreso) {
        List<AttachmentEntity> adjuntos =
                attachmentRepository.findByProjectIdAndDeletedAtIsNullOrderByIdAsc(proyectoId);

        // Un proyecto sin adjuntos declara una fase de cero y la da por
        // terminada: es un caso normal —se juzga solo con la ficha—, no un error.
        progreso.fase(FaseDelAnalisis.EXTRACCION, adjuntos.size());

        List<DocumentoAnalizable> documentos = new ArrayList<>();
        int hechos = 0;
        for (AttachmentEntity adjunto : adjuntos) {
            TextoExtraido extraido = textoDe(adjunto);
            documentos.add(new DocumentoAnalizable(
                    adjunto.getId(), adjunto.getOriginalName(), extraido));
            progreso.avanzar(++hechos);
        }
        return documentos;
    }

    /** Devuelve lo cacheado si existe; si no, extrae y lo guarda. */
    private TextoExtraido textoDe(AttachmentEntity adjunto) {
        return textoRepository.findByAttachmentId(adjunto.getId())
                .map(TextoDelProyectoService::comoExtraido)
                .orElseGet(() -> extraerYGuardar(adjunto));
    }

    private TextoExtraido extraerYGuardar(AttachmentEntity adjunto) {
        TextoExtraido extraido;
        try (ExtraccionAislada aislada = new ExtraccionAislada(limites.tiempoMaximo())) {
            extraido = aislada.ejecutar(
                    adjunto.getOriginalName(), () -> extraerDelAlmacenamiento(adjunto));
        }

        textoRepository.save(extraido.analizable()
                ? AttachmentExtractedTextEntity.conTexto(adjunto.getId(), extraido.texto())
                : AttachmentExtractedTextEntity.noAnalizable(
                        adjunto.getId(), extraido.motivoDeDescarte()));
        return extraido;
    }

    /**
     * Lee el objeto y extrae. Corre dentro del hilo aislado, así que puede
     * tardar sin comprometer la petición.
     */
    private TextoExtraido extraerDelAlmacenamiento(AttachmentEntity adjunto) throws IOException {
        byte[] contenido;
        try (InputStream flujo = almacenamiento.abrir(adjunto.getStoredName())) {
            contenido = flujo.readAllBytes();
        }

        String nombre = adjunto.getOriginalName();
        if (nombre != null && nombre.toLowerCase(Locale.ROOT).endsWith(".zip")) {
            return desdeComprimido(contenido);
        }
        return extractor.extraer(nombre, contenido);
    }

    /**
     * Un comprimido aporta el texto de los documentos que lleva dentro,
     * concatenado y con el nombre de cada uno como encabezado, para que el
     * origen siga siendo rastreable.
     */
    private TextoExtraido desdeComprimido(byte[] contenido) {
        List<DocumentoDelComprimido> documentos;
        try {
            documentos = apertura.abrir(contenido);
        } catch (ComprimidoRechazadoException rechazado) {
            LOGGER.warn("Comprimido rechazado al preparar el análisis");
            return TextoExtraido.noAnalizable(rechazado.getMessage());
        }

        StringBuilder texto = new StringBuilder();
        for (DocumentoDelComprimido documento : documentos) {
            TextoExtraido parcial = extractor.extraer(documento.nombre(), documento.contenido());
            if (parcial.analizable()) {
                texto.append("### ").append(documento.nombre()).append('\n')
                        .append(parcial.texto()).append("\n\n");
            }
        }

        if (texto.isEmpty()) {
            return TextoExtraido.noAnalizable(
                    "Ningún documento del comprimido tenía texto analizable");
        }
        return TextoExtraido.de(texto.toString());
    }

    private static TextoExtraido comoExtraido(AttachmentExtractedTextEntity fila) {
        return fila.isAnalyzable()
                ? TextoExtraido.de(fila.getExtractedText())
                : TextoExtraido.noAnalizable(fila.getSkipReason());
    }

    /** Un adjunto con su texto, listo para trocear y citar. */
    public record DocumentoAnalizable(Long adjuntoId, String nombre, TextoExtraido texto) {
    }
}
