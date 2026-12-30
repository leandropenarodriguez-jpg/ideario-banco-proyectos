package com.ideario.banco.analysis.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ideario.banco.shared.config.AnalisisProperties;
import java.time.Duration;
import org.junit.jupiter.api.Test;

/**
 * Sin proveedor configurado el sistema arranca y el análisis queda deshabilitado
 * con un mensaje comprensible, no con una excepción sin contexto.
 */
class MotorDeshabilitadoTest {

    @Test
    void sinClaveElMotorNoEstaDisponibleYDiceQueFaltaLaClave() {
        MotorDeAnalisis motor = deshabilitadoCon(null, "https://proveedor/v1/chat/completions");

        assertThat(motor.estaDisponible()).isFalse();
        assertThat(motor.motivoDeIndisponibilidad())
                .contains("deshabilitado")
                .contains("app.analisis.api-key");
    }

    @Test
    void unaClaveEnBlancoCuentaComoSinConfigurar() {
        assertThat(deshabilitadoCon("   ", "https://proveedor").estaDisponible()).isFalse();
    }

    @Test
    void analizarSinClaveExplicaPorQueEnVezDeReventar() {
        MotorDeAnalisis motor = deshabilitadoCon(null, "");

        assertThatThrownBy(() -> motor.analizar("instrucción", "insumo", "{}"))
                .isInstanceOf(MotorNoDisponibleException.class)
                .hasMessageContaining("app.analisis.api-key");
    }

    @Test
    void conClavePeroSinEndpointTampocoHayAQuienLlamar() {
        // Configurar la clave no inventa un proveedor: sin endpoint no hay a
        // quién hablarle, y el motivo tiene que decir eso y no mentir.
        MotorDeAnalisis motor = deshabilitadoCon("clave-de-prueba", "");

        assertThat(motor.estaDisponible()).isFalse();
        assertThat(motor.motivoDeIndisponibilidad())
                .contains("ningún proveedor conectado")
                .contains("app.analisis.endpoint");
    }

    @Test
    void lasPropiedadesNuncaExponenLaClave() {
        AnalisisProperties propiedades = propiedadesCon("clave-secretisima", "https://proveedor");

        assertThat(propiedades.toString()).doesNotContain("clave-secretisima");
        assertThat(propiedades.estaConfigurado()).isTrue();
    }

    @Test
    void sinProveedorElSistemaSeCableaConElMotorDeshabilitado() {
        MotorDeAnalisis motor = cablear(propiedadesCon(null, ""));

        assertThat(motor).isInstanceOf(MotorDeshabilitado.class);
        assertThat(motor.estaDisponible()).isFalse();
    }

    @Test
    void conProveedorElSistemaSeCableaConElAdaptadorProtegido() {
        // Con clave y endpoint sí hay a quién llamar, y la llamada tiene que ir
        // envuelta en el reintento y el cortafuegos, no desnuda.
        MotorDeAnalisis motor = cablear(
                propiedadesCon("clave-de-prueba", "https://proveedor/v1/chat/completions"));

        assertThat(motor).isInstanceOf(MotorResiliente.class);
        assertThat(motor.estaDisponible()).isTrue();
    }

    private static MotorDeAnalisis cablear(AnalisisProperties propiedades) {
        return new ConfiguracionDelMotorDeAnalisis()
                .motorDeAnalisis(propiedades, new ObjectMapper());
    }

    private static MotorDeAnalisis deshabilitadoCon(String apiKey, String endpoint) {
        return MotorDeshabilitado.porFaltaDeConfiguracion(propiedadesCon(apiKey, endpoint));
    }

    private static AnalisisProperties propiedadesCon(String apiKey, String endpoint) {
        return new AnalisisProperties(
                endpoint, apiKey, "modelo-x", "rubrica-v1",
                Duration.ofSeconds(120), 120000, 2, 5, Duration.ofMinutes(5));
    }
}
