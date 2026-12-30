package com.ideario.banco.analysis.service;

import com.ideario.banco.analysis.domain.FaseDelAnalisis;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis.ValoracionDeDimension;
import com.ideario.banco.shared.config.AnalisisProperties;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Orquesta el análisis: bloque a bloque y después síntesis.
 *
 * <p>Cada llamada al motor se valida contra el esquema, se convierte a tipos y
 * se reintenta un número acotado de veces si no encaja. Agotados los intentos el
 * análisis se marca fallido: <strong>nunca</strong> se guarda una salida a
 * medias como si fuera válida, porque el ingeniero confía en lo que lee y un
 * análisis incompleto que se presenta como bueno es peor que no tenerlo.
 *
 * <p>El resultado pasa siempre por el verificador de citas antes de devolverse.
 * Ese es el punto donde lo inventado se cae.
 */
@Service
public class AnalizadorDeProyecto {

    private static final Logger LOGGER = LoggerFactory.getLogger(AnalizadorDeProyecto.class);

    private final MotorDeAnalisis motor;
    private final LectorDeSalidaDelMotor lector;
    private final SintetizadorDeDimensiones sintetizador;
    private final VerificadorDeCitas verificador;
    private final AnalisisProperties propiedades;

    public AnalizadorDeProyecto(
            MotorDeAnalisis motor,
            LectorDeSalidaDelMotor lector,
            SintetizadorDeDimensiones sintetizador,
            VerificadorDeCitas verificador,
            AnalisisProperties propiedades) {
        this.motor = motor;
        this.lector = lector;
        this.sintetizador = sintetizador;
        this.verificador = verificador;
        this.propiedades = propiedades;
    }

    public AnalisisRealizado analizar(InsumoDelAnalisis insumo) {
        return analizar(insumo, ProgresoDeAnalisis.NINGUNO);
    }

    /**
     * Lo mismo, anotando por qué bloque va.
     *
     * <p>Recibe el puerto y no el identificador del análisis a propósito: este
     * orquestador sabe de bloques y de modelos, y si además supiera de filas
     * quedaría atado al almacenamiento y no se podría probar sin base de datos.
     */
    public AnalisisRealizado analizar(InsumoDelAnalisis insumo, ProgresoDeAnalisis progreso) {
        if (!motor.estaDisponible()) {
            throw new MotorNoDisponibleException(motor.motivoDeIndisponibilidad());
        }

        List<List<ValoracionDeDimension>> porBloque = new ArrayList<>();
        String modelo = propiedades.modelo();

        // Un proyecto sin texto analizable se juzga solo con la ficha, que es lo
        // que manda de todas formas. No es un caso de error.
        List<BloqueDeTexto> bloques = insumo.bloques().isEmpty()
                ? List.of(new BloqueDeTexto(0, null, ""))
                : insumo.bloques();

        // Entrada y salida se llevan por separado y no como un único total: el
        // proveedor las tarifa a precios distintos, así que sumarlas aquí haría
        // imposible calcular el coste después.
        AtomicLong entrada = new AtomicLong();
        AtomicLong salida = new AtomicLong();

        // El denominador se conoce antes de empezar, que es lo que hace honesto
        // el porcentaje: no se estima, se cuenta.
        progreso.fase(FaseDelAnalisis.EVALUACION, bloques.size());

        int hechos = 0;
        for (BloqueDeTexto bloque : bloques) {
            RespuestaDelMotor respuesta = conReintentos(insumo, bloque, entrada, salida);
            exigirQueQuedeTecho(entrada.get() + salida.get());
            modelo = respuesta.modelo();
            porBloque.add(lector.leer(respuesta.contenido()));
            // Se anota DESPUÉS de que el bloque esté leído y validado: anunciar
            // el avance antes contaría como hecho un bloque que todavía puede
            // agotar los reintentos y tumbar el análisis entero.
            progreso.avanzar(++hechos);
        }

        ResultadoDelAnalisis crudo = new ResultadoDelAnalisis(
                propiedades.versionDelPrompt(), modelo, sintetizador.sintetizar(porBloque));

        // Primero se descarta lo que no se puede rastrear, y solo después se
        // exige la rúbrica completa: al revés, una rúbrica que pasa el conteo
        // podría estar sostenida por hallazgos inventados.
        ResultadoDelAnalisis verificado = verificador.verificar(
                crudo, insumo.camposPresentes(), insumo.totalDeBloques());
        verificador.exigirRubricaCompleta(verificado);

        return new AnalisisRealizado(
                verificado, acotado(entrada.get()), acotado(salida.get()));
    }

    /**
     * El techo de gasto es configurable y nada impide subirlo por encima de lo
     * que cabe en un entero. Se acota al guardar en vez de reventar: perder
     * precisión en un contador de coste absurdo es mejor que tirar un análisis
     * que ya se pagó.
     */
    private static int acotado(long unidades) {
        return (int) Math.min(unidades, Integer.MAX_VALUE);
    }

    /**
     * Un análisis se detiene al pasarse del techo en vez de seguir gastando.
     *
     * <p>No se entrega lo analizado hasta ahí: un resultado que solo miró la
     * mitad de los bloques se leería como si los hubiera mirado todos, y el
     * ingeniero decidiría sobre un análisis incompleto creyéndolo entero. Falla
     * diciendo qué techo se pasó, que es lo que permite subirlo o recortar el
     * documento.
     */
    private void exigirQueQuedeTecho(long gastadas) {
        if (gastadas <= propiedades.maxUnidadesPorAnalisis()) {
            return;
        }
        LOGGER.warn("Análisis detenido por techo de gasto: {} unidades sobre un techo de {}",
                gastadas, propiedades.maxUnidadesPorAnalisis());
        // Tipo propio y NO MotorNoDisponibleException: aquí el proveedor sí
        // respondió y sí cobró, así que la ejecución no se devuelve. Compartir
        // excepción hacía que un techo superado reintegrara el crédito de un
        // trabajo ya pagado, de forma repetible.
        throw new TechoDeGastoSuperadoException(
                "El análisis se detuvo al superar el techo de "
                        + propiedades.maxUnidadesPorAnalisis()
                        + " unidades configurado en app.analisis.max-unidades-por-analisis. "
                        + "Reduzca los adjuntos del proyecto o suba el techo.");
    }

    /**
     * Reintenta solo cuando la salida no encaja en el esquema. Un motor no
     * disponible no se reintenta: no es un fallo transitorio de formato sino que
     * no hay a quién llamar.
     *
     * <p>El gasto se acumula por <strong>llamada</strong> y no por bloque: un
     * intento cuyo resultado se descarta se pagó igual, y no contarlo dejaría el
     * techo por debajo de lo que de verdad se consumió.
     */
    private RespuestaDelMotor conReintentos(
            InsumoDelAnalisis insumo, BloqueDeTexto bloque,
            AtomicLong entrada, AtomicLong salida) {

        String instruccion = ConstructorDeInstruccion.para(insumo, bloque);
        String textoDelBloque = ConstructorDeInstruccion.insumoDe(insumo, bloque);
        SalidaDelMotorInvalidaException ultimoFallo = null;

        for (int intento = 0; intento <= propiedades.maxReintentos(); intento++) {
            RespuestaDelMotor respuesta = motor.analizar(
                    instruccion, textoDelBloque, EsquemaDeLaRubrica.json());
            entrada.addAndGet(respuesta.unidadesEntrada());
            salida.addAndGet(respuesta.unidadesSalida());
            try {
                lector.leer(respuesta.contenido());
                return respuesta;
            } catch (SalidaDelMotorInvalidaException noEncaja) {
                ultimoFallo = noEncaja;
                LOGGER.warn("Salida del modelo inválida en el intento {} de {}",
                        intento + 1, propiedades.maxReintentos() + 1);
            }
        }
        throw ultimoFallo;
    }
}
