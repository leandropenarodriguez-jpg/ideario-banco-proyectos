package com.ideario.banco.analysis.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis;
import com.ideario.banco.analysis.service.TextoDelProyectoService.DocumentoAnalizable;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * Ejecuta el análisis fuera del hilo de la petición.
 *
 * <p><strong>No es transaccional a propósito.</strong> Mantener una transacción
 * abierta durante la descarga S3, la extracción de texto y las llamadas HTTP al
 * proveedor retendría conexiones de HikariCP durante minutos y ocultaría el
 * estado {@code EN_PROCESO} a {@link EscritorDeProgreso}, bloqueando tanto el
 * progreso en vivo como el barrido de análisis colgados. Cada cambio de estado
 * se confirma en su propia transacción corta mediante {@link EscritorDeProgreso}.
 */
@Component
public class EjecutorDelAnalisis {

    private static final Logger LOGGER = LoggerFactory.getLogger(EjecutorDelAnalisis.class);

    private final EscritorDeProgreso escritor;
    private final TextoDelProyectoService textoDelProyecto;
    private final EnsambladorDelInsumo ensamblador;
    private final AnalizadorDeProyecto analizador;
    private final FichaParaAnalisis fichaParaAnalisis;
    private final DecisionAutomatica decisionAutomatica;
    private final ObjectMapper objectMapper;
    private final ProgresoDelAnalisisService progresoDelAnalisis;

    public EjecutorDelAnalisis(
            EscritorDeProgreso escritor,
            TextoDelProyectoService textoDelProyecto,
            EnsambladorDelInsumo ensamblador,
            AnalizadorDeProyecto analizador,
            FichaParaAnalisis fichaParaAnalisis,
            DecisionAutomatica decisionAutomatica,
            ObjectMapper objectMapper,
            ProgresoDelAnalisisService progresoDelAnalisis) {
        this.escritor = escritor;
        this.textoDelProyecto = textoDelProyecto;
        this.ensamblador = ensamblador;
        this.analizador = analizador;
        this.fichaParaAnalisis = fichaParaAnalisis;
        this.decisionAutomatica = decisionAutomatica;
        this.objectMapper = objectMapper;
        this.progresoDelAnalisis = progresoDelAnalisis;
    }

    /**
     * Corre en su propio hilo. Un fallo aquí no puede arrastrar nada de la
     * petición que lo lanzó, que ya terminó.
     */
    @Async
    public void ejecutar(EncargoDeAnalisis encargo) {
        if (!escritor.iniciar(encargo.analisisId())) {
            LOGGER.warn("Análisis {} desaparecido antes de ejecutarse", encargo.analisisId());
            return;
        }
        progresoDelAnalisis.avisarAQuienMire(encargo.analisisId());

        long comienzo = System.currentTimeMillis();
        ProgresoDeAnalisis progreso = progresoDelAnalisis.para(encargo.analisisId());
        ResultadoDelAnalisis resultadoCompletado = null;

        try {
            Map<String, String> ficha = fichaParaAnalisis.de(encargo.proyectoId());
            List<DocumentoAnalizable> documentos =
                    textoDelProyecto.de(encargo.proyectoId(), progreso);
            InsumoDelAnalisis insumo = ensamblador.ensamblar(ficha, documentos);

            AnalisisRealizado realizado = analizador.analizar(insumo, progreso);
            ResultadoDelAnalisis resultado = realizado.resultado();

            // Las unidades son las que consumió el proveedor, no el número de
            // bloques ni el de dimensiones: esas columnas existen para auditar
            // coste, y el panel de administración las presenta como tal.
            escritor.completar(
                    encargo.analisisId(),
                    objectMapper.writeValueAsString(resultado),
                    resultado.modelo(),
                    resultado.versionDelPrompt(),
                    realizado.unidadesEntrada(),
                    realizado.unidadesSalida(),
                    System.currentTimeMillis() - comienzo);
            resultadoCompletado = resultado;

        } catch (MotorNoDisponibleException apagado) {
            escritor.fallar(encargo.analisisId(), apagado.getMessage());

        } catch (TechoDeGastoSuperadoException seFueDePresupuesto) {
            escritor.fallar(encargo.analisisId(), seFueDePresupuesto.getMessage());

        } catch (SalidaDelMotorInvalidaException noEncaja) {
            escritor.fallar(
                    encargo.analisisId(),
                    "El modelo no devolvió un análisis con el formato exigido: "
                            + noEncaja.getMessage());

        } catch (JsonProcessingException | RuntimeException fallo) {
            LOGGER.error("Análisis {} fallido: {}",
                    encargo.analisisId(), fallo.getClass().getSimpleName());
            escritor.fallar(
                    encargo.analisisId(),
                    "El análisis no se pudo completar por un error interno");
        } finally {
            progresoDelAnalisis.notificarYCerrar(encargo.analisisId());
        }

        if (resultadoCompletado != null && encargo.decideLaMaquina()) {
            decidirSiProcede(encargo, resultadoCompletado);
        }
    }

    /**
     * Un fallo al decidir <strong>no</strong> invalida el análisis.
     *
     * <p>La transacción que marcó el análisis como completado ya se confirmó, así
     * que la clave foránea de {@code project_reviews} hacia
     * {@code project_analyses} nunca bloquea al ejecutor.
     */
    private void decidirSiProcede(EncargoDeAnalisis encargo, ResultadoDelAnalisis resultado) {
        try {
            decisionAutomatica.aplicar(encargo, resultado);
        } catch (RuntimeException noSePudo) {
            LOGGER.warn("El análisis {} se completó pero su decisión automática no se pudo "
                            + "aplicar ({}). El proyecto queda a la espera de una persona.",
                    encargo.analisisId(), noSePudo.getClass().getSimpleName());
        }
    }
}
