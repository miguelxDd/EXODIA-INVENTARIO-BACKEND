package com.exodia.inventario.config;

import com.exodia.sesion.SeguridadApi;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig extends SeguridadApi {
    public SecurityConfig() {
        super("inventario");
    }

    @Override
    protected void autorizarConsultas(AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry rutas) {
        rutas.requestMatchers(HttpMethod.POST, "/api/v1/ventas-ajustes")
                .hasAnyAuthority("ROLE_inventario", "ROLE_ventas");
        rutas.requestMatchers(HttpMethod.POST, "/api/v1/registro-control/documentos")
                .hasAnyAuthority("ROLE_inventario", "ROLE_ventas");
        rutas.requestMatchers(HttpMethod.PUT, "/api/v1/unidades/*/proyeccion").hasAuthority("ROLE_catalogo");
        rutas.requestMatchers(HttpMethod.GET, "/api/v1/unidades", "/api/v1/unidades/*/uso")
                .hasAnyAuthority("ROLE_inventario", "ROLE_catalogo");
        rutas.requestMatchers(HttpMethod.GET, "/api/v1/unidades/*")
                .hasAnyAuthority("ROLE_inventario", "ROLE_ventas", "ROLE_catalogo");
        rutas.requestMatchers(HttpMethod.GET, "/api/v1/inventario/stock/disponible-fefo", "/api/v1/bodegas/*", "/api/v1/ventas-ajustes/salidas/*")
                .hasAnyAuthority("ROLE_inventario", "ROLE_ventas");
    }
}
