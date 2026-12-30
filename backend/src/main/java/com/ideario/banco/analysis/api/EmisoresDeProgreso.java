package com.ideario.banco.analysis.api;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Quién está mirando el progreso de qué análisis.
 *
 * <p>Es un atajo para no preguntar cada segundo, <strong>no una fuente de
 * verdad</strong>. El progreso se guarda en la base con independencia de que
 * haya alguien escuchando; si esto se cayera entero, lo único que se pierde es
 * la inmediatez, y el endpoint de consulta sigue diciendo lo mismo.
 *
 * <p>Un mismo análisis puede tener varios oyentes —el autor y un administrador
 * mirando a la vez— así que cada uno tiene su emisor y todos reciben.
 *
 * <p><strong>Esto vive en memoria y no funciona con más de una instancia.</strong>
 * Un cliente conectado a la réplica A no vería el progreso de un análisis que
 * corre en la B. Es el mismo supuesto de despliegue único que ya asumen
 * {@code ControlDeTasa} y {@code AvisoDeEsperaExcesiva}, y se deja escrito en vez
 * de resuelto: hacerlo con réplicas exige un canal compartido —Redis, o el
 * propio Postgres con LISTEN/NOTIFY— y esa decisión no se toma de paso.
 */
@Component
public class EmisoresDeProgreso {

    private static final Logger LOGGER = LoggerFactory.getLogger(EmisoresDeProgreso.class);

    private final Map<Long, List<SseEmitter>> porAnalisis = new ConcurrentHashMap<>();

    /**
     * Registra un oyente y devuelve su emisor.
     *
     * <p>Los tres finales —terminado, expirado y roto— retiran el emisor. Sin
     * eso, un navegador cerrado dejaría un emisor muerto en el mapa para siempre
     * y cada aviso intentaría escribirle.
     */
    public SseEmitter registrar(Long analisisId, long timeoutMs) {
        SseEmitter emisor = new SseEmitter(timeoutMs);
        porAnalisis.computeIfAbsent(analisisId, id -> new CopyOnWriteArrayList<>()).add(emisor);

        emisor.onCompletion(() -> retirar(analisisId, emisor));
        emisor.onTimeout(() -> retirar(analisisId, emisor));
        emisor.onError(error -> retirar(analisisId, emisor));
        return emisor;
    }

    /**
     * Avisa a quien esté mirando.
     *
     * <p>Se llama <strong>después</strong> de que el progreso esté confirmado en
     * la base: un evento que anuncia un avance que luego deshace un rollback
     * miente, y quien lo lea no tiene forma de enterarse.
     *
     * <p>Un fallo escribiendo a un oyente no puede afectar a los demás ni al
     * análisis: se retira ese emisor y se sigue.
     */
    public void avisar(Long analisisId, Object dato) {
        List<SseEmitter> emisores = porAnalisis.get(analisisId);
        if (emisores == null || emisores.isEmpty()) {
            return;
        }
        for (SseEmitter emisor : emisores) {
            try {
                emisor.send(SseEmitter.event().name("progreso").data(dato));
            } catch (IOException | IllegalStateException seFue) {
                // Lo normal es que el cliente cerrase la pestaña.
                retirar(analisisId, emisor);
            }
        }
    }

    /** Cierra a todos los oyentes de un análisis que ya terminó. */
    public void cerrar(Long analisisId) {
        List<SseEmitter> emisores = porAnalisis.remove(analisisId);
        if (emisores == null) {
            return;
        }
        for (SseEmitter emisor : emisores) {
            try {
                emisor.complete();
            } catch (RuntimeException yaEstaba) {
                LOGGER.debug("Un emisor del análisis {} ya estaba cerrado", analisisId);
            }
        }
    }

    /** Cuántos oyentes tiene un análisis. Para las pruebas y para diagnosticar. */
    public int cuantosEscuchan(Long analisisId) {
        List<SseEmitter> emisores = porAnalisis.get(analisisId);
        return emisores == null ? 0 : emisores.size();
    }

    private void retirar(Long analisisId, SseEmitter emisor) {
        List<SseEmitter> emisores = porAnalisis.get(analisisId);
        if (emisores == null) {
            return;
        }
        emisores.remove(emisor);
        // El mapa no puede crecer sin fin: un análisis sin oyentes no deja rastro.
        if (emisores.isEmpty()) {
            porAnalisis.remove(analisisId, emisores);
        }
    }
}
