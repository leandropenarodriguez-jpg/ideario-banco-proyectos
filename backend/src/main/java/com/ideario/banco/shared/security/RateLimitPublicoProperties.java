package com.ideario.banco.shared.security;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Límite por IP del repositorio abierto, <strong>separado</strong> del de
 * autenticación (AGENTS.md §4).
 *
 * <p>Son dos problemas distintos y compartían contador. El de acceso defiende
 * contraseñas: diez intentos cada cinco minutos es lo correcto, porque nadie
 * teclea la suya cincuenta veces. El público no defiende ningún secreto —no hay
 * nada que adivinar en un listado de proyectos publicados—; solo evita que
 * alguien tumbe el servicio a fuerza de peticiones.
 *
 * <p>Con un solo presupuesto de diez, el repositorio abierto se apagaba solo:
 * cargar la pantalla ya gasta dos peticiones, y cada filtro, cada proyecto
 * abierto y cada descarga gastan otra. Y como una universidad saca a todo su
 * campus por una sola IP de salida, bastaban tres personas hojeando a la vez
 * para dejar sin repositorio —y sin poder iniciar sesión— a la institución
 * entera.
 *
 * <p>El techo sigue existiendo: sin él, el listado abierto sería el sitio más
 * cómodo desde el que dejar el sistema sin servicio.
 *
 * <p>Un aviso para cuando esto crezca: {@code ControlDeTasa} purga las ventanas
 * vencidas recorriendo el mapa entero en cada petición. Con tráfico de acceso
 * —escaso— da igual, y con el tráfico público de un banco de proyectos regional
 * también. Si algún día esto recibe visitas de verdad, esa purga pasa a ser un
 * recorrido por petición sobre tantas entradas como IPs distintas haya en la
 * ventana, y toca cambiarla por una caducidad perezosa o un almacén compartido
 * —que además hará falta en cuanto haya más de una instancia—.
 */
@Validated
@ConfigurationProperties("app.security.rate-limit-publico")
public record RateLimitPublicoProperties(
        @Positive @DefaultValue("300") int maxAttempts,
        @NotNull @DefaultValue("5m") Duration window) {
}
