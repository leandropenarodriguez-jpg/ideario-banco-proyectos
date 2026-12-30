package com.ideario.banco.shared.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ideario.banco.shared.error.ApiError;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.springframework.core.annotation.Order;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfigurationSource;

/**
 * Cadena de seguridad de la API REST.
 *
 * <p>Se declara aparte de {@code SecurityConfig} y con precedencia explícita
 * porque aquella no se modifica: al no llevar {@code securityMatcher} responde
 * a cualquier ruta, así que esta debe evaluarse antes para que {@code /api/v1/**}
 * use JWT. {@code SecurityConfig} sigue cubriendo todo lo demás —actuator,
 * documentación y cualquier ruta futura— cerrado por defecto.
 */
@Configuration
public class ApiSecurityConfig {

    static final String RUTA_LOGIN = "/api/v1/auth/login";
    static final String RUTA_REFRESH = "/api/v1/auth/refresh";
    /**
     * El registro es la única ruta que revela si un correo existe (RF-003 lo
     * exige), así que va con el mismo control de tasa que el acceso: sin él, ese
     * 409 convierte el alta en un oráculo para enumerar el directorio.
     */
    static final String RUTA_REGISTRO = "/api/v1/auth/registro";

    /**
     * El registro es público y pide municipio, así que su catálogo tiene que
     * poder leerse sin sesión o el formulario no se puede completar. Son códigos
     * DANE: datos oficiales y públicos, sin nada personal. Solo se abre la
     * lectura.
     */
    static final String RUTA_MUNICIPIOS = "/api/v1/geo/municipios";

    /**
     * El mismo catálogo DANE, ordenado en tres niveles para los filtros de zona.
     * Se abre por el mismo motivo y con el mismo alcance: lectura de geografía
     * oficial, sin un solo dato de proyecto ni de persona.
     */
    static final String RUTA_TERRITORIO = "/api/v1/geo/territorio";
    static final String RUTA_CATALOGO_ODS = "/api/v1/ods";
    /**
     * Profesores vigentes disponibles como docentes a cargo durante el registro
     * público de estudiantes. Solo expone id, nombre, institución y programa
     * (sin correos ni estados de cuenta, RN-010).
     */
    static final String RUTA_TUTORES = "/api/v1/tutores";

    /**
     * Repositorio público (RF-022, RF-023). Se declaran <strong>una por una</strong>
     * y no como {@code /api/v1/publico/**}: con el comodín, cualquier ruta futura
     * colocada bajo ese prefijo por descuido quedaría abierta al mundo sin que
     * nadie tomara la decisión.
     */
    static final String RUTA_PUBLICA_PROYECTOS = "/api/v1/publico/proyectos";
    static final String RUTA_PUBLICA_PROYECTO = "/api/v1/publico/proyectos/{codigo}";
    static final String RUTA_PUBLICA_ADJUNTO = "/api/v1/publico/adjuntos/{id}/contenido";

    /**
     * Prefijo con control de tasa: sin autenticación no hay nada que encarezca
     * un raspado masivo del repositorio.
     */
    static final String PREFIJO_PUBLICO = "/api/v1/publico/";

    /**
     * Catálogos con los que el repositorio abierto puebla sus filtros.
     *
     * <p>Se sirven desde el módulo público y no se abre `/catalogos/*`, que
     * sigue exigiendo sesión: aquel es la administración del catálogo y este es
     * una lista de nombres para un desplegable. Mismos datos, audiencias
     * distintas y contratos distintos, igual que el resto de lo público.
     */
    static final String RUTA_PUBLICA_FILTROS = "/api/v1/publico/filtros";

    /**
     * Lecturas del mapa. Se abren una a una: compartir el prefijo con el
     * control de tasa no convierte en pública ninguna ruta futura.
     */
    static final String RUTA_MAPA_CONFIGURACION = "/api/v1/mapa/configuracion";
    static final String RUTA_MAPA_CALOR = "/api/v1/mapa/calor";
    static final String RUTA_MAPA_AGREGADOS = "/api/v1/mapa/agregados";
    static final String RUTA_MAPA_DEPARTAMENTOS = "/api/v1/mapa/departamentos";
    static final String RUTA_MAPA_LIMITES = "/api/v1/mapa/limites";
    static final String RUTA_MAPA_MUNICIPIOS = "/api/v1/mapa/municipios";
    static final String RUTA_MAPA_PROYECTOS = "/api/v1/mapa/proyectos";
    static final String RUTA_MAPA_PROYECTO = "/api/v1/mapa/proyectos/{codigo}";
    static final String RUTA_MAPA_FILTROS = "/api/v1/mapa/filtros";
    static final String RUTA_INDICADORES_ODS = "/api/v1/ods/indicadores";

    static final String PREFIJO_MAPA = "/api/v1/mapa/";

    @Bean
    @Order(1)
    SecurityFilterChain apiSecurityFilterChain(
            HttpSecurity http,
            CorsConfigurationSource corsConfigurationSource,
            ObjectMapper objectMapper,
            RateLimitProperties limite,
            RateLimitPublicoProperties limitePublico) throws Exception {

        return http
                .securityMatcher("/api/v1/**")
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(HttpMethod.POST, RUTA_LOGIN, RUTA_REFRESH, RUTA_REGISTRO)
                        .permitAll()
                        .requestMatchers(HttpMethod.GET, RUTA_MUNICIPIOS).permitAll()
                        .requestMatchers(HttpMethod.GET, RUTA_TERRITORIO).permitAll()
                        .requestMatchers(HttpMethod.GET, RUTA_CATALOGO_ODS).permitAll()
                        .requestMatchers(HttpMethod.GET, RUTA_TUTORES).permitAll()
                        .requestMatchers(HttpMethod.GET, RUTA_PUBLICA_PROYECTOS).permitAll()
                        .requestMatchers(HttpMethod.GET, RUTA_PUBLICA_PROYECTO).permitAll()
                        .requestMatchers(HttpMethod.GET, RUTA_PUBLICA_ADJUNTO).permitAll()
                        .requestMatchers(HttpMethod.GET, RUTA_PUBLICA_FILTROS).permitAll()
                        .requestMatchers(HttpMethod.GET, RUTA_MAPA_CONFIGURACION).permitAll()
                        .requestMatchers(HttpMethod.GET, RUTA_MAPA_CALOR).permitAll()
                        .requestMatchers(HttpMethod.GET, RUTA_MAPA_AGREGADOS).permitAll()
                        .requestMatchers(HttpMethod.GET, RUTA_MAPA_DEPARTAMENTOS).permitAll()
                        .requestMatchers(HttpMethod.GET, RUTA_MAPA_LIMITES).permitAll()
                        .requestMatchers(HttpMethod.GET, RUTA_MAPA_MUNICIPIOS).permitAll()
                        .requestMatchers(HttpMethod.GET, RUTA_MAPA_PROYECTOS).permitAll()
                        .requestMatchers(HttpMethod.GET, RUTA_MAPA_PROYECTO).permitAll()
                        .requestMatchers(HttpMethod.GET, RUTA_MAPA_FILTROS).permitAll()
                        .requestMatchers(HttpMethod.GET, RUTA_INDICADORES_ODS).permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter()))
                        .authenticationEntryPoint((request, response, exception) -> escribirError(
                                objectMapper, response, request.getRequestURI(),
                                HttpStatus.UNAUTHORIZED, "Autenticación requerida")))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint((request, response, exception) -> escribirError(
                                objectMapper, response, request.getRequestURI(),
                                HttpStatus.UNAUTHORIZED, "Autenticación requerida"))
                        .accessDeniedHandler((request, response, exception) -> escribirError(
                                objectMapper, response, request.getRequestURI(),
                                HttpStatus.FORBIDDEN, "No tiene permisos para realizar esta operación")))
                // Dos presupuestos con nombres propios en OncePerRequestFilter: el de
                // acceso defiende contraseñas y el público protege los endpoints
                // anónimos (repositorio, mapa, geografía, catálogo ODS y docentes).
                .addFilterBefore(
                        new FiltroDeControlDeTasa(
                                "autenticacion",
                                new ControlDeTasa(limite.maxAttempts(), limite.window()),
                                Set.of(RUTA_LOGIN, RUTA_REFRESH, RUTA_REGISTRO),
                                Set.of(),
                                objectMapper),
                        BearerTokenAuthenticationFilter.class)
                .addFilterBefore(
                        new FiltroDeControlDeTasa(
                                "publico",
                                new ControlDeTasa(
                                        limitePublico.maxAttempts(), limitePublico.window()),
                                Set.of(
                                        RUTA_CATALOGO_ODS,
                                        RUTA_INDICADORES_ODS,
                                        RUTA_MUNICIPIOS,
                                        RUTA_TERRITORIO,
                                        RUTA_TUTORES),
                                Set.of(PREFIJO_PUBLICO, PREFIJO_MAPA),
                                objectMapper),
                        BearerTokenAuthenticationFilter.class)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .build();
    }

    /**
     * El rol viaja en un único claim {@code rol} y se traduce a la autoridad
     * {@code ROLE_<ROL>} que consumen las anotaciones {@code @PreAuthorize}.
     */
    private static JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter autoridades = new JwtGrantedAuthoritiesConverter();
        autoridades.setAuthoritiesClaimName(UsuarioAutenticado.CLAIM_ROL);
        autoridades.setAuthorityPrefix("ROLE_");

        JwtAuthenticationConverter convertidor = new JwtAuthenticationConverter();
        convertidor.setJwtGrantedAuthoritiesConverter(autoridades);
        return convertidor;
    }

    private static void escribirError(
            ObjectMapper objectMapper,
            HttpServletResponse response,
            String path,
            HttpStatus status,
            String message) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), new ApiError(
                Instant.now(), status.value(), status.getReasonPhrase(), message, path, List.of()));
    }
}
