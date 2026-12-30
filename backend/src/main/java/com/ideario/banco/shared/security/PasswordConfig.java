package com.ideario.banco.shared.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class PasswordConfig {

    /** AGENTS.md §4: BCrypt con fuerza mínima 12. */
    static final int FUERZA_BCRYPT = 12;

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(FUERZA_BCRYPT);
    }
}
