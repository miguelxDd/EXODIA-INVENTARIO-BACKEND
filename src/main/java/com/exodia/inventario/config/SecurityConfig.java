package com.exodia.inventario.config;

import com.exodia.sesion.SeguridadApi;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig extends SeguridadApi {
    public SecurityConfig() {
        super("inventario");
    }
}
