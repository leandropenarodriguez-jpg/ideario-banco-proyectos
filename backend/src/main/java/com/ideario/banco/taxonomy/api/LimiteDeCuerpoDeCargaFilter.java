package com.ideario.banco.taxonomy.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ideario.banco.shared.error.ApiError;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Tope explícito del cuerpo de las cargas de taxonomía (1 MB). Un JSON sin
 * límite es una vía de agotamiento de memoria; la profundidad ya la fija el
 * contrato tipado de cuatro niveles.
 *
 * <p>Con {@code Content-Length} declarado se responde 413 antes de leer nada.
 * Sin él (cuerpo troceado), el flujo se corta al superar el tope: la petición
 * falla como cuerpo ilegible, pero nunca llega a acumularse en memoria.
 */
public class LimiteDeCuerpoDeCargaFilter extends OncePerRequestFilter {

    static final long MAXIMO_DE_BYTES = 1_048_576;
    static final String PREFIJO_DE_CARGAS = "/api/v1/taxonomia/cargas";

    private final ObjectMapper objectMapper;

    public LimiteDeCuerpoDeCargaFilter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith(PREFIJO_DE_CARGAS);
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        if (request.getContentLengthLong() > MAXIMO_DE_BYTES) {
            escribirCuerpoExcedido(request, response);
            return;
        }
        filterChain.doFilter(new PeticionAcotada(request), response);
    }

    private void escribirCuerpoExcedido(
            HttpServletRequest request, HttpServletResponse response) throws IOException {
        HttpStatus estado = HttpStatus.PAYLOAD_TOO_LARGE;
        response.setStatus(estado.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), new ApiError(
                Instant.now(), estado.value(), estado.getReasonPhrase(),
                "La carga supera el tamaño máximo de 1 MB",
                request.getRequestURI(), List.of()));
    }

    private static final class PeticionAcotada extends HttpServletRequestWrapper {

        private PeticionAcotada(HttpServletRequest request) {
            super(request);
        }

        @Override
        public ServletInputStream getInputStream() throws IOException {
            return new FlujoAcotado(super.getInputStream());
        }
    }

    private static final class FlujoAcotado extends ServletInputStream {

        private final ServletInputStream delegado;
        private long leidos;

        private FlujoAcotado(ServletInputStream delegado) {
            this.delegado = delegado;
        }

        @Override
        public int read() throws IOException {
            int byteLeido = delegado.read();
            if (byteLeido >= 0) {
                registrar(1);
            }
            return byteLeido;
        }

        @Override
        public int read(byte[] destino, int desde, int cuantos) throws IOException {
            int leidosAhora = delegado.read(destino, desde, cuantos);
            if (leidosAhora > 0) {
                registrar(leidosAhora);
            }
            return leidosAhora;
        }

        private void registrar(int cantidad) throws IOException {
            leidos += cantidad;
            if (leidos > MAXIMO_DE_BYTES) {
                throw new IOException("La carga supera el tamaño máximo de 1 MB");
            }
        }

        @Override
        public boolean isFinished() {
            return delegado.isFinished();
        }

        @Override
        public boolean isReady() {
            return delegado.isReady();
        }

        @Override
        public void setReadListener(ReadListener listener) {
            delegado.setReadListener(listener);
        }
    }
}
