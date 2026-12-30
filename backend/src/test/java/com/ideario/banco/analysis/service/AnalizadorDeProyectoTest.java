package com.ideario.banco.analysis.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ideario.banco.analysis.domain.DimensionDeRubrica;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis.Estado;
import com.ideario.banco.analysis.domain.ResultadoDelAnalisis.ValoracionDeDimension;
import com.ideario.banco.shared.config.AnalisisProperties;
import com.ideario.banco.support.MotorDeAnalisisDeterminista;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * El orquestador del análisis.
 *
 * <p>Toda la suite corre contra el motor determinista: ninguna prueba llama a un
 * proveedor externo ni gasta dinero.
 */
class AnalizadorDeProyectoTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final LectorDeSalidaDelMotor lector = new LectorDeSalidaDelMotor(objectMapper);
    private final SintetizadorDeDimensiones sintetizador = new SintetizadorDeDimensiones();
    private final VerificadorDeCitas verificador = new VerificadorDeCitas();

    @Test
    void unAnalisisCompletoDevuelveLasSeisDimensiones() {
        MotorDeAnalisisDeterminista motor =
                new MotorDeAnalisisDeterminista().devolviendo(rubricaCompleta());

        ResultadoDelAnalisis resultado = analizadorCon(motor).analizar(insumo()).resultado();

        assertThat(resultado.dimensiones()).hasSize(DimensionDeRubrica.values().length);
        assertThat(resultado.versionDelPrompt()).isEqualTo("rubrica-v1");
    }

    @Test
    void unaSalidaQueNoCumpleElEsquemaNoSeGuarda() {
        // Se reintenta el número acotado de veces y después falla. Nunca se
        // devuelve un resultado a medias como si fuera bueno.
        MotorDeAnalisisDeterminista motor = new MotorDeAnalisisDeterminista()
                .devolviendo("{ esto no es json valido", "tampoco esto", "ni esto");

        assertThatThrownBy(() -> analizadorCon(motor).analizar(insumo()))
                .isInstanceOf(SalidaDelMotorInvalidaException.class);
    }

    @Test
    void seReintentaElNumeroAcotadoDeVeces() {
        MotorDeAnalisisDeterminista motor = new MotorDeAnalisisDeterminista()
                .devolviendo("basura", "basura", "basura");

        assertThatThrownBy(() -> analizadorCon(motor).analizar(insumo()))
                .isInstanceOf(SalidaDelMotorInvalidaException.class);

        // Dos reintentos configurados: tres llamadas en total, ni una más.
        assertThat(motor.llamadas()).isEqualTo(3);
    }

    @Test
    void unaSalidaValidaTrasUnFalloSeAprovecha() {
        MotorDeAnalisisDeterminista motor = new MotorDeAnalisisDeterminista()
                .devolviendo("basura", rubricaCompleta());

        ResultadoDelAnalisis resultado = analizadorCon(motor).analizar(insumo()).resultado();

        assertThat(resultado.dimensiones()).hasSize(6);
        // Dos del reintento más una de la lectura definitiva.
        assertThat(motor.llamadas()).isEqualTo(2);
    }

    @Test
    void unHallazgoQueCitaAlgoInexistenteNoSobreviveAlAnalisis() {
        // El modelo devuelve JSON impecable citando un campo que la ficha no
        // tiene: es exactamente la alucinación dentro del esquema que el
        // verificador existe para atrapar.
        MotorDeAnalisisDeterminista motor = new MotorDeAnalisisDeterminista()
                .devolviendo(rubricaCitando("campo_de_ficha", "presupuestoDetallado"));

        ResultadoDelAnalisis resultado = analizadorCon(motor).analizar(insumo()).resultado();

        ValoracionDeDimension rigor = dimension(resultado, DimensionDeRubrica.RIGOR);
        assertThat(rigor.hallazgos()).isEmpty();
        assertThat(rigor.estado()).isEqualTo(Estado.AUSENTE);
    }

    @Test
    void unHallazgoQueCitaUnCampoRealSobrevive() {
        MotorDeAnalisisDeterminista motor = new MotorDeAnalisisDeterminista()
                .devolviendo(rubricaCitando("campo_de_ficha", "metodologia"));

        ResultadoDelAnalisis resultado = analizadorCon(motor).analizar(insumo()).resultado();

        assertThat(dimension(resultado, DimensionDeRubrica.RIGOR).hallazgos()).hasSize(1);
    }

    @Test
    void unaSeccionAusenteSeReportaComoAusenteYNoSeRellena() {
        MotorDeAnalisisDeterminista motor =
                new MotorDeAnalisisDeterminista().devolviendo(rubricaConAusente());

        ResultadoDelAnalisis resultado = analizadorCon(motor).analizar(insumo()).resultado();
        ValoracionDeDimension impacto = dimension(resultado, DimensionDeRubrica.IMPACTO);

        assertThat(impacto.estado()).isEqualTo(Estado.AUSENTE);
        assertThat(impacto.valoracion()).isEmpty();
        assertThat(impacto.hallazgos()).isEmpty();
    }

    @Test
    void sinMotorDisponibleSeExplicaEnVezDeReventar() {
        MotorDeAnalisisDeterminista motor =
                new MotorDeAnalisisDeterminista().apagado("Falta configurar la clave");

        assertThatThrownBy(() -> analizadorCon(motor).analizar(insumo()))
                .isInstanceOf(MotorNoDisponibleException.class)
                .hasMessageContaining("Falta configurar la clave");
    }

    @Test
    void unProyectoSinTextoAnalizableSeJuzgaSoloConLaFicha() {
        // No es un error: la ficha es la fuente principal de todas formas.
        MotorDeAnalisisDeterminista motor =
                new MotorDeAnalisisDeterminista().devolviendo(rubricaCompleta());
        InsumoDelAnalisis sinTexto = new InsumoDelAnalisis(
                Map.of("metodologia", "Muestreo por conglomerados"), List.of(),
                List.of("escaneo.pdf — sin texto seleccionable"));

        ResultadoDelAnalisis resultado = analizadorCon(motor).analizar(sinTexto).resultado();

        assertThat(resultado.dimensiones()).hasSize(6);
        assertThat(motor.llamadas()).isEqualTo(1);
    }

    @Test
    void unAnalisisQueSuperaElTechoDeGastoSeDetieneEnVezDeSeguirConsumiendo() {
        // Un documento con muchos bloques es un análisis largo, y un análisis
        // largo cuesta dinero. El techo está configurado desde el principio; lo
        // que faltaba era que alguien lo mirara.
        MotorDeAnalisisDeterminista motor = new MotorDeAnalisisDeterminista()
                .devolviendo(rubricaCompleta(), rubricaCompleta(), rubricaCompleta());

        // El tipo cambió en M5, y el cambio es el arreglo de un fallo de dinero:
        // esto compartía excepción con «no hay proveedor al que pagar», y el
        // ejecutor devolvía la ejecución al verla. Pero al superar el techo el
        // proveedor SÍ respondió y SÍ cobró los bloques hechos hasta ahí, así que
        // se pagaba dos veces. Lo que esta prueba comprueba —que el análisis se
        // detiene en vez de seguir consumiendo— no cambió.
        assertThatThrownBy(() -> analizadorCon(motor, 200).analizar(insumoDeTresBloques()))
                .isInstanceOf(TechoDeGastoSuperadoException.class)
                .hasMessageContaining("techo")
                .hasMessageContaining("max-unidades-por-analisis");

        // El motor determinista gasta 150 unidades por llamada: la segunda pasa
        // de 200 y la tercera no llega a hacerse.
        assertThat(motor.llamadas()).isEqualTo(2);
    }

    @Test
    void unAnalisisQueCabeEnElTechoSaleAdelante() {
        MotorDeAnalisisDeterminista motor = new MotorDeAnalisisDeterminista()
                .devolviendo(rubricaCompleta(), rubricaCompleta(), rubricaCompleta());

        assertThat(analizadorCon(motor, 500).analizar(insumoDeTresBloques())
                .resultado().dimensiones())
                .hasSize(6);
        assertThat(motor.llamadas()).isEqualTo(3);
    }

    @Test
    void elCosteQueSeDevuelveEsElQueConsumioElProveedor() {
        // La regresión que este bloque vino a cerrar: las unidades acababan en
        // una variable local y lo que se guardaba en `input_units` era el número
        // de bloques. Poner precio a un crédito sobre eso sería ponerlo sobre un
        // dato que no mide el gasto.
        MotorDeAnalisisDeterminista motor = new MotorDeAnalisisDeterminista()
                .devolviendo(rubricaCompleta(), rubricaCompleta(), rubricaCompleta());

        AnalisisRealizado realizado =
                analizadorCon(motor, 500).analizar(insumoDeTresBloques());

        // Tres bloques, tres llamadas. El motor determinista gasta 100 de
        // entrada y 50 de salida en cada una: ni el conteo de bloques (3) ni el
        // de dimensiones (6) se parecen a esto.
        assertThat(motor.llamadas()).isEqualTo(3);
        assertThat(realizado.unidadesEntrada()).isEqualTo(300);
        assertThat(realizado.unidadesSalida()).isEqualTo(150);
    }

    @Test
    void unReintentoQueSeDescartaTambienSePaga() {
        // La llamada fallida se cobró igual. No contarla dejaría el coste por
        // debajo de lo que de verdad se consumió, que es justo el error que
        // haría barato lo que no lo es.
        MotorDeAnalisisDeterminista motor = new MotorDeAnalisisDeterminista()
                .devolviendo("basura", rubricaCompleta());

        AnalisisRealizado realizado = analizadorCon(motor).analizar(insumo());

        assertThat(motor.llamadas()).isEqualTo(2);
        assertThat(realizado.unidadesEntrada()).isEqualTo(200);
        assertThat(realizado.unidadesSalida()).isEqualTo(100);
    }

    // ----- Utilidades --------------------------------------------------------

    private AnalizadorDeProyecto analizadorCon(MotorDeAnalisisDeterminista motor) {
        return analizadorCon(motor, 120000);
    }

    private AnalizadorDeProyecto analizadorCon(
            MotorDeAnalisisDeterminista motor, int techoDeGasto) {
        return new AnalizadorDeProyecto(
                motor, lector, sintetizador, verificador, propiedades(techoDeGasto));
    }

    private static AnalisisProperties propiedades(int techoDeGasto) {
        return new AnalisisProperties("", "clave", "modelo-x", "rubrica-v1",
                Duration.ofSeconds(120), techoDeGasto, 2, 5, Duration.ofMinutes(5));
    }

    private static InsumoDelAnalisis insumoDeTresBloques() {
        return new InsumoDelAnalisis(
                Map.of("metodologia", "Muestreo por conglomerados"),
                List.of(new BloqueDeTexto(0, "informe.pdf", "Primero"),
                        new BloqueDeTexto(1, "informe.pdf", "Segundo"),
                        new BloqueDeTexto(2, "informe.pdf", "Tercero")),
                List.of());
    }

    private static InsumoDelAnalisis insumo() {
        return new InsumoDelAnalisis(
                Map.of("metodologia", "Muestreo por conglomerados",
                        "objetivoGeneral", "Caracterizar la situación"),
                List.of(new BloqueDeTexto(0, "informe.pdf", "Texto del informe")),
                List.of());
    }

    private static ValoracionDeDimension dimension(
            ResultadoDelAnalisis resultado, DimensionDeRubrica cual) {
        return resultado.dimensiones().stream()
                .filter(valoracion -> valoracion.dimension() == cual)
                .findFirst().orElseThrow();
    }

    private static String rubricaCompleta() {
        return rubricaCitando("campo_de_ficha", "metodologia");
    }

    /** Rúbrica con las seis dimensiones; solo `rigor` lleva hallazgo. */
    private static String rubricaCitando(String tipo, String referencia) {
        StringBuilder json = new StringBuilder("{\"dimensiones\":[");
        DimensionDeRubrica[] todas = DimensionDeRubrica.values();

        for (int i = 0; i < todas.length; i++) {
            DimensionDeRubrica dimension = todas[i];
            boolean llevaHallazgo = dimension == DimensionDeRubrica.RIGOR;
            json.append("""
                    {"dimension":"%s","estado":"valorada","valoracion":"Valoración de %s",
                     "hallazgos":%s,
                     "recomendaciones":["Detallar el muestreo"],"confianza":"media"}
                    """.formatted(dimension.clave(), dimension.clave(),
                    llevaHallazgo
                            ? """
                              [{"observacion":"La metodología es parcial",
                                "origenTipo":"%s","origenReferencia":"%s"}]
                              """.formatted(tipo, referencia)
                            : "[]"));
            if (i < todas.length - 1) {
                json.append(',');
            }
        }
        return json.append("]}").toString();
    }

    private static String rubricaConAusente() {
        StringBuilder json = new StringBuilder("{\"dimensiones\":[");
        DimensionDeRubrica[] todas = DimensionDeRubrica.values();

        for (int i = 0; i < todas.length; i++) {
            DimensionDeRubrica dimension = todas[i];
            boolean ausente = dimension == DimensionDeRubrica.IMPACTO;
            json.append("""
                    {"dimension":"%s","estado":"%s","valoracion":"%s","hallazgos":%s,
                     "recomendaciones":[],"confianza":"baja"}
                    """.formatted(
                    dimension.clave(),
                    ausente ? "ausente" : "valorada",
                    ausente ? "" : "Valoración",
                    ausente ? "[]" : """
                            [{"observacion":"Observación","origenTipo":"campo_de_ficha",
                              "origenReferencia":"metodologia"}]
                            """));
            if (i < todas.length - 1) {
                json.append(',');
            }
        }
        return json.append("]}").toString();
    }
}
