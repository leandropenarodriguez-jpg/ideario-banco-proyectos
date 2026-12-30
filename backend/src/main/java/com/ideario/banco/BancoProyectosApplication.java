package com.ideario.banco;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@ConfigurationPropertiesScan
// El análisis por IA es lento y corre fuera del hilo de la petición (bloque 2.A).
@org.springframework.scheduling.annotation.EnableAsync
// El aviso de espera excesiva no puede salir de ninguna transición: nadie hace
// nada, y por eso hay que avisar. Que el tiempo pase no es un evento (bloque 2.C).
@org.springframework.scheduling.annotation.EnableScheduling
public class BancoProyectosApplication {

    public static void main(String[] args) {
        SpringApplication.run(BancoProyectosApplication.class, args);
    }
}
