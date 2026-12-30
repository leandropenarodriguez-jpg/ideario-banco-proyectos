package com.ideario.banco.project.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/** El marcador de lectura del borrador: qué se guarda y qué se hace con lo ilegible. */
class PasoDeBorradorTest {

    @Test
    void elValorPersistidoEsLaClaveYNoLaPosicion() {
        assertThat(PasoDeBorrador.IDENTIFICACION.valorPersistido()).isEqualTo("identificacion");
        assertThat(PasoDeBorrador.ENVIO.valorPersistido()).isEqualTo("envio");
        assertThat(PasoDeBorrador.values())
                .extracting(PasoDeBorrador::valorPersistido)
                .doesNotHaveDuplicates();
    }

    @Test
    void laPosicionEsHumanaYElTotalSaleDelPropioEnum() {
        assertThat(PasoDeBorrador.IDENTIFICACION.numero()).isEqualTo(1);
        assertThat(PasoDeBorrador.ENVIO.numero()).isEqualTo(PasoDeBorrador.total());
        assertThat(PasoDeBorrador.total()).isEqualTo(PasoDeBorrador.values().length);
    }

    @Test
    void loQueLlegaDeFueraSeValidaYLoQueSaleDeBaseSeTolera() {
        assertThatThrownBy(() -> PasoDeBorrador.desdeValorPersistido("resumen"))
                .isInstanceOf(IllegalArgumentException.class);

        // Asimetría a propósito, y aquí queda fijada: un marcador ilegible en
        // base deja al autor en el primer paso, nunca sin poder abrir su
        // borrador. Es lo contrario que ProjectStatus, donde adivinar sería un
        // fallo de seguridad.
        assertThat(PasoDeBorrador.desdeValorGuardado("resumen"))
                .isEqualTo(PasoDeBorrador.primero());
        assertThat(PasoDeBorrador.desdeValorGuardado(null))
                .isEqualTo(PasoDeBorrador.primero());
        assertThat(PasoDeBorrador.desdeValorGuardado("documentos"))
                .isEqualTo(PasoDeBorrador.DOCUMENTOS);
    }

    /**
     * El primer paso no puede ser cualquiera: es donde acaban los borradores
     * migrados y los marcadores ilegibles, y también donde abre un proyecto
     * recién creado.
     */
    @Test
    void elPrimeroEsElPrimeroDelFormulario() {
        assertThat(PasoDeBorrador.primero()).isEqualTo(PasoDeBorrador.values()[0]);
        assertThat(PasoDeBorrador.primero()).isEqualTo(PasoDeBorrador.IDENTIFICACION);
    }
}
