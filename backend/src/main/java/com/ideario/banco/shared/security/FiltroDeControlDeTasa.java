package com.ideario.banco.shared.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ideario.banco.shared.error.ApiError;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

/** Aplica {@link ControlDeTasa} por IP a las rutas de autenticación. */
public class FiltroDeControlDeTasa extends OncePerRequestFilter {

    private final String nombreDePresupuesto;
    private final ControlDeTasa controlDeTasa;
    private final Set<String> rutasLimitadas;
    private final Set<String> prefijosLimitados;
    private final ObjectMapper objectMapper;

    public FiltroDeControlDeTasa(
            ControlDeTasa controlDeTasa, Set<String> rutasLimitadas, ObjectMapper objectMapper) {
        this("predeterminado", controlDeTasa, rutasLimitadas, Set.of(), objectMapper);
    }

    /**
     * @param prefijosLimitados para familias de rutas cuyo camino lleva variables,
     *                          como la descarga pública de un adjunto, donde una
     *                          lista de rutas exactas no puede casar
     */
    public FiltroDeControlDeTasa(
            ControlDeTasa controlDeTasa,
            Set<String> rutasLimitadas,
            Set<String> prefijosLimitados,
            ObjectMapper objectMapper) {
        this("predeterminado", controlDeTasa, rutasLimitadas, prefijosLimitados, objectMapper);
    }

    public FiltroDeControlDeTasa(
            String nombreDePresupuesto,
            ControlDeTasa controlDeTasa,
            Set<String> rutasLimitadas,
            Set<String> prefijosLimitados,
            ObjectMapper objectMapper) {
        this.nombreDePresupuesto = nombreDePresupuesto;
        this.controlDeTasa = controlDeTasa;
        this.rutasLimitadas = Set.copyOf(rutasLimitadas);
        this.prefijosLimitados = Set.copyOf(prefijosLimitados);
        this.objectMapper = objectMapper;
    }

    @Override
    protected String getAlreadyFilteredAttributeName() {
        return getClass().getName() + "." + nombreDePresupuesto + ALREADY_FILTERED_SUFFIX;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String ruta = request.getRequestURI();
        return !rutasLimitadas.contains(ruta)
                && prefijosLimitados.stream().noneMatch(ruta::startsWith);
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        Instant ahora = Instant.now();
        String clave = direccionDelCliente(request);
        if (controlDeTasa.permite(clave, ahora)) {
            chain.doFilter(request, response);
            return;
        }

        int reintentarEn = controlDeTasa.segundosParaReintentar(clave, ahora);
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(reintentarEn));
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), new ApiError(
                ahora,
                HttpStatus.TOO_MANY_REQUESTS.value(),
                HttpStatus.TOO_MANY_REQUESTS.getReasonPhrase(),
                "Demasiados intentos. Espere " + reintentarEn + " segundos antes de volver a intentarlo.",
                request.getRequestURI(),
                List.of()));
    }

    /**
     * Deliberadamente no se lee {@code X-Forwarded-For} a mano: es una cabecera
     * que el cliente puede escribir, y rotarla dejaría el límite sin efecto. En
     * producción el perfil `prod` fija {@code forward-headers-strategy: native}
     * junto con {@code server.tomcat.remoteip.internal-proxies}, de modo que
     * Tomcat solo traduce la cabecera cuando llega desde un proxy interno de
     * confianza y {@code getRemoteAddr()} devuelve la dirección real del cliente.
     */
    private static String direccionDelCliente(HttpServletRequest request) {
        return request.getRemoteAddr();
    }
}
