package com.ideario.banco.support;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Base de las pruebas de API.
 *
 * <p>Se usa {@code MockMvc} sobre el entorno web simulado y no un servidor
 * real: recorre la cadena de filtros de Spring Security completa —que es lo que
 * hay que verificar— sin levantar Tomcat.
 *
 * <p>El contenedor se declara estático y se arranca una sola vez para todas las
 * subclases; delegarlo en {@code @Container} lo recrearía por clase y
 * multiplicaría el tiempo del build.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(ConfiguracionDePruebas.class)
public abstract class IntegracionApiTest {

    protected static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16.14-bookworm")
                    .withDatabaseName("ideario_test")
                    .withUsername("ideario_test")
                    .withPassword("ideario_test_password");

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void configurarAplicacion(DynamicPropertyRegistry registro) {
        registro.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registro.add("spring.datasource.username", POSTGRES::getUsername);
        registro.add("spring.datasource.password", POSTGRES::getPassword);
        registro.add("app.security.jwt.secret",
                () -> "test-jwt-secret-0123456789-0123456789-0123456789");
        registro.add("app.storage.endpoint", () -> "http://localhost:9000");
        registro.add("app.storage.region", () -> "us-east-1");
        registro.add("app.storage.bucket", () -> "ideario-proyectos-test");
        registro.add("app.storage.access-key", () -> "test-access-key");
        registro.add("app.storage.secret-key", () -> "test-secret-key");
        registro.add("app.storage.path-style-access", () -> "true");
        // El límite por IP es real y el contexto se comparte entre métodos de
        // prueba: sin subirlo, el propio banco de pruebas se autobloquearía.
        // El comportamiento del límite se verifica aparte en ControlDeTasaTest.
        registro.add("app.security.rate-limit.max-attempts", () -> "1000");
        // La tarea de espera excesiva queda desarmada («-» es el valor con el
        // que Spring desactiva un cron). Si no, una suite ejecutada a las siete
        // de la mañana insertaría avisos en mitad de las pruebas que cuentan
        // notificaciones, y ese es el peor fallo posible: el que solo aparece a
        // una hora del día. Su comportamiento se verifica llamándola a mano en
        // AvisoDeEsperaExcesivaTest.
        registro.add("app.notificaciones.cron-espera-excesiva", () -> "-");
    }

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    @Autowired
    protected FabricaDeDatosDePrueba datos;
}
