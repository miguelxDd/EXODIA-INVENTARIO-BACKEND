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
        rutas.requestMatchers(HttpMethod.GET, "/api/v1/inventario/bodegas/opciones").authenticated();
        // Ventas y Compras eligen bodega en sus pantallas; escribirlas sigue siendo de Inventario.
        rutas.requestMatchers(HttpMethod.GET, "/api/v1/bodegas", "/api/v1/bodegas/*")
                .hasAnyAuthority("ROLE_inventario", "ROLE_ventas", "ROLE_compras");
        rutas.requestMatchers(HttpMethod.PUT, "/api/v1/unidades/*/proyeccion",
                "/api/v1/conversiones-unidad/*/proyeccion").hasAuthority("ROLE_catalogo");
        rutas.requestMatchers(HttpMethod.GET, "/api/v1/conversiones-unidad")
                .hasAnyAuthority("ROLE_inventario", "ROLE_catalogo");
        rutas.requestMatchers(HttpMethod.GET, "/api/v1/unidades", "/api/v1/unidades/*/uso")
                .hasAnyAuthority("ROLE_inventario", "ROLE_catalogo");
        rutas.requestMatchers(HttpMethod.GET, "/api/v1/unidades/*")
                .hasAnyAuthority("ROLE_inventario", "ROLE_catalogo");
    }

    @Override
    protected void autorizarInterno(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry rutas) {
        rutas.requestMatchers(HttpMethod.POST, "/interno/v1/ventas-ajustes")
                .hasAuthority("inventario.salida_venta.registrar");
        rutas.requestMatchers(HttpMethod.GET, "/interno/v1/ventas-ajustes/salidas/*")
                .hasAuthority("inventario.salida_venta.consultar");
        rutas.requestMatchers(HttpMethod.POST, "/interno/v1/registro-control/documentos")
                .hasAuthority("inventario.registro_control.adjuntar");
        rutas.requestMatchers(HttpMethod.GET, "/interno/v1/sucursales/*/uso")
                .hasAuthority("inventario.sucursal.consultar_uso");
        rutas.requestMatchers("/interno/v1/reservas/ventas", "/interno/v1/reservas/ventas/**")
                .hasAuthority("inventario.reserva_venta.gestionar");
        rutas.requestMatchers(HttpMethod.GET, "/interno/v1/bodegas/*", "/interno/v1/stock/disponible-fefo", "/interno/v1/unidades/*")
                .hasAuthority("inventario.disponibilidad.consultar");
    }
}
