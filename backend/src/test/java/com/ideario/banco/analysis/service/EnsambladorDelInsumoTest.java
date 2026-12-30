package com.ideario.banco.analysis.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.ideario.banco.analysis.service.TextoDelProyectoService.DocumentoAnalizable;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** El insumo: la ficha manda, el documento complementa. */
class EnsambladorDelInsumoTest {

    private final EnsambladorDelInsumo ensamblador =
            new EnsambladorDelInsumo(new TroceadorDeTexto(200, 10));

    @Test
    void losCamposConContenidoSonLosQueSePuedenCitar() {
        Map<String, String> ficha = EnsambladorDelInsumo.fichaDe(
                "Título", "Resumen", null, "  ", "Objetivo",
                List.of("Uno", "Dos"), "Metodología", null, List.of("clave"));

        InsumoDelAnalisis insumo = ensamblador.ensamblar(ficha, List.of());

        assertThat(insumo.camposPresentes())
                .contains("titulo", "resumen", "objetivoGeneral", "objetivosEspecificos",
                        "metodologia", "palabrasClave")
                // Un campo ausente o en blanco no está: citarlo delata invención.
                .doesNotContain("planteamientoProblema", "justificacion", "impacto");
    }

    @Test
    void losIndicesDeBloqueNoSeRepitenEntreDocumentos() {
        // Dos bloques con el mismo índice harían ambigua cualquier cita.
        List<DocumentoAnalizable> documentos = List.of(
                documento("uno.pdf", textoLargo("alfa")),
                documento("dos.pdf", textoLargo("beta")));

        InsumoDelAnalisis insumo = ensamblador.ensamblar(Map.of(), documentos);

        List<Integer> indices = insumo.bloques().stream().map(BloqueDeTexto::indice).toList();
        assertThat(indices).doesNotHaveDuplicates();
        assertThat(indices).isEqualTo(
                java.util.stream.IntStream.range(0, indices.size()).boxed().toList());
    }

    @Test
    void cadaBloqueSabeDeQueDocumentoSalio() {
        InsumoDelAnalisis insumo = ensamblador.ensamblar(
                Map.of(), List.of(documento("informe.pdf", "Contenido del informe.")));

        assertThat(insumo.bloques().getFirst().documento()).isEqualTo("informe.pdf");
    }

    @Test
    void losDocumentosNoAnalizablesSeListanConSuMotivo() {
        // El modelo tiene que saber que existen pero no se leyeron: si no, un
        // proyecto con todos sus anexos ilegibles parecería no tener anexos.
        List<DocumentoAnalizable> documentos = List.of(
                new DocumentoAnalizable(1L, "escaneo.pdf",
                        TextoExtraido.noAnalizable("El PDF no tiene texto seleccionable")));

        InsumoDelAnalisis insumo = ensamblador.ensamblar(Map.of(), documentos);

        assertThat(insumo.bloques()).isEmpty();
        assertThat(insumo.documentosNoAnalizables()).hasSize(1);
        assertThat(insumo.documentosNoAnalizables().getFirst())
                .contains("escaneo.pdf")
                .contains("no tiene texto seleccionable");
    }

    @Test
    void elInsumoNuncaVuelcaSuContenidoEnLaRepresentacionParaLogs() {
        InsumoDelAnalisis insumo = ensamblador.ensamblar(
                Map.of("titulo", "dato confidencial del proyecto"),
                List.of(documento("informe.pdf", "texto reservado")));

        assertThat(insumo.toString())
                .doesNotContain("dato confidencial")
                .doesNotContain("texto reservado");
    }

    private static DocumentoAnalizable documento(String nombre, String texto) {
        return new DocumentoAnalizable(1L, nombre, TextoExtraido.de(texto));
    }

    private static String textoLargo(String marca) {
        return (marca + " palabra ".repeat(80) + "final.\n\n").repeat(4);
    }
}
