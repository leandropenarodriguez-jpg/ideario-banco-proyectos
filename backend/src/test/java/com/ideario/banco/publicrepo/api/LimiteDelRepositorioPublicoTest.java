package com.ideario.banco.publicrepo.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ideario.banco.support.IntegracionApiTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * El repositorio público no puede compartir presupuesto con el antifuerza bruta.
 *
 * <p>El límite por IP existe para que nadie pruebe contraseñas a mansalva: diez
 * intentos cada cinco minutos es lo correcto para un formulario de acceso. Pero
 * el mismo contador cubría {@code /api/v1/publico/}, que es lo que usa un
 * visitante anónimo para <em>hojear</em>. Cargar la pantalla ya gasta dos
 * peticiones, y cada filtro, cada proyecto abierto y cada descarga gastan otra.
 *
 * <p>Lo que lo vuelve grave es dónde se despliega esto: una universidad saca a
 * todo su campus por una sola IP. Con un presupuesto compartido de diez, el
 * repositorio abierto —justo la parte pensada para que la vea cualquiera— se
 * apagaba para la institución entera en cuanto tres personas lo abrían a la vez,
 * y de paso se quedaban todos sin poder iniciar sesión.
 *
 * <p>Va todo en un solo método a propósito: el contador vive en el contexto de
 * Spring, que se comparte entre métodos de prueba, así que repartir la secuencia
 * haría que el resultado dependiera del orden de ejecución.
 */
class LimiteDelRepositorioPublicoTest extends IntegracionApiTest {

    private static final int TECHO_PUBLICO = 6;

    /**
     * Solo se estrecha el público. El de acceso lo fija la clase base en 1000
     * para que el propio banco de pruebas no se autobloquee, y un
     * {@code @DynamicPropertySource} de la subclase no lo anula —comprobado—.
     * Da igual: que el de acceso sea estrecho lo cubre {@code ControlDeTasaTest};
     * lo que aquí se comprueba es que son <strong>dos</strong> presupuestos.
     */
    @DynamicPropertySource
    static void estrecharElLimitePublico(DynamicPropertyRegistry registro) {
        registro.add("app.security.rate-limit-publico.max-attempts", () -> TECHO_PUBLICO);
    }

    @BeforeEach
    void prepararDatos() {
        datos.limpiar();
    }

    @Test
    void elRepositorioPublicoTieneSuPropioTechoYNoGastaElDeAcceso() throws Exception {
        // 1. El repositorio abierto tiene techo. Sin él sería el sitio más
        //    cómodo desde el que dejar el sistema sin servicio.
        for (int i = 0; i < TECHO_PUBLICO; i++) {
            mockMvc.perform(get("/api/v1/publico/filtros")).andExpect(status().isOk());
        }
        mockMvc.perform(get("/api/v1/publico/filtros"))
                .andExpect(status().isTooManyRequests());

        // 2. Y agotarlo entero no toca el presupuesto de acceso. Antes, hojear
        //    dejaba a la misma IP sin poder entrar; ahora el login responde por
        //    lo que valen las credenciales y no por cuánto se ha hojeado.
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"quien.sea@unimagdalena.edu.co\",\"password\":\"X\"}"))
                .andExpect(status().isUnauthorized());
    }
}
