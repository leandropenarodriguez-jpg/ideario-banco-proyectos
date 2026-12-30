package com.ideario.banco.publicrepo.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.ideario.banco.support.IntegracionApiTest;
import com.ideario.banco.user.domain.RoleName;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class ConsultaDeCandidatosPublicadosTest extends IntegracionApiTest {

    @Autowired
    private ConsultaDeCandidatosPublicados consulta;

    private long autorId;
    private long otroAutorId;

    @BeforeEach
    void prepararDatos() {
        datos.limpiar();
        autorId = datos.crearUsuario(
                "autor.candidatos@ideario.test",
                "Autor de candidatos",
                "Adm1n.Ideario2026",
                RoleName.ESTUDIANTE,
                true,
                "aprobada");
        otroAutorId = datos.crearUsuario(
                "otro.candidatos@ideario.test",
                "Otro autor",
                "Adm1n.Ideario2026",
                RoleName.PROFESOR,
                true,
                "aprobada");
    }

    @Test
    void soloComparaContraPublicadosConsentidosYExcluyeElProyectoActual() {
        long actual = datos.crearProyecto(
                "PRY-2026-0100", "Sistema inteligente para medir el agua",
                autorId, "borrador");
        publicado(
                "PRY-2026-0101", "Sistema inteligente para medir agua costera");
        datos.crearProyecto(
                "PRY-2026-0102",
                "Sistema inteligente para medir agua privada",
                otroAutorId,
                "borrador");
        datos.crearProyecto(
                "PRY-2026-0103",
                "Sistema inteligente para medir agua sin consentimiento",
                otroAutorId,
                "publicado");
        publicado("PRY-2026-0104", "Proyecto agrícola no relacionado");

        var candidatos = consulta.para(actual, "Sistema inteligente para medir el agua");

        assertThat(candidatos)
                .extracting(CandidatoPublicado::codigo)
                .containsExactly("PRY-2026-0101");
        assertThat(candidatos.getFirst().enlace())
                .isEqualTo("/repositorio/PRY-2026-0101");
        assertThat(candidatos.getFirst().porcentajeParecido()).isEqualTo(80);
    }

    @Test
    void encuentraLasMismasPalabrasReordenadasYLasPuntuaAntesDeRecortar() {
        long actual = datos.crearProyecto(
                "PRY-2026-0200", "Diseño de sistema de agua comunitaria",
                autorId, "borrador");

        for (int numero = 1; numero <= 51; numero++) {
            publicado(
                    "PRY-2026-%04d".formatted(200 + numero),
                    "Diseño de sistema territorial número " + numero);
        }
        publicado(
                "PRY-2026-0999",
                "Sistema de agua comunitaria diseño");

        var candidatos = consulta.para(actual, "Diseño de sistema de agua comunitaria");

        assertThat(candidatos).hasSize(50);
        assertThat(candidatos.getFirst().codigo()).isEqualTo("PRY-2026-0999");
        assertThat(candidatos.getFirst().porcentajeParecido()).isEqualTo(100);
    }

    @Test
    void descartaUnSolapamientoQueNoAlcanzaElMinimoInformativo() {
        long actual = datos.crearProyecto(
                "PRY-2026-0300",
                "Sistema hídrico comunitario sostenible rural costero",
                autorId,
                "borrador");
        publicado(
                "PRY-2026-0301",
                "Sistema cafetero universitario productivo innovador digital");

        assertThat(consulta.para(
                actual, "Sistema hídrico comunitario sostenible rural costero"))
                .isEmpty();
    }

    private long publicado(String codigo, String titulo) {
        long proyectoId = datos.crearProyecto(codigo, titulo, otroAutorId, "publicado");
        datos.otorgarConsentimiento(proyectoId, otroAutorId);
        return proyectoId;
    }
}
