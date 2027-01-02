package com.exodia.inventario.config;

import com.exodia.sesion.SeguridadApi;
import com.exodia.sesion.Sesion;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authorization.AuthorizationDecision;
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
    protected void autorizarInterno(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry rutas) {
        rutas.requestMatchers(HttpMethod.GET, "/interno/v1/unidades", "/interno/v1/unidades/*/uso",
                "/interno/v1/conversiones-unidad").hasAuthority("inventario.unidad.consultar");
        rutas.requestMatchers(HttpMethod.PUT, "/interno/v1/unidades/*/proyeccion",
                "/interno/v1/conversiones-unidad/*/proyeccion").hasAuthority("inventario.unidad.proyectar");
        rutas.requestMatchers(HttpMethod.POST, "/interno/v1/recepciones/por-referencia/*/resolver")
                .hasAuthority("inventario.recepcion.resolver");
        rutas.requestMatchers(HttpMethod.POST, "/interno/v1/devoluciones-proveedor/por-referencia/*/resolver")
                .hasAuthority("inventario.recepcion.resolver");
        rutas.requestMatchers(HttpMethod.POST, "/interno/v1/devoluciones-proveedor/*/reintegrar")
                .hasAuthority("inventario.devolucion_proveedor.reintegrar");
        rutas.requestMatchers(HttpMethod.POST, "/interno/v1/inspecciones/liberar")
                .hasAuthority("inventario.recepcion.liberar_inspeccion");
        rutas.requestMatchers(HttpMethod.POST, "/interno/v1/ajustes-costo")
                .hasAuthority("inventario.ajuste_costo.registrar");
        rutas.requestMatchers(HttpMethod.GET, "/interno/v1/consignaciones/consumos",
                        "/interno/v1/consignaciones/devoluciones")
                .hasAuthority("inventario.consignacion.consultar");
        rutas.requestMatchers(HttpMethod.POST, "/interno/v1/consignaciones/liquidaciones")
                .hasAuthority("inventario.consignacion.liquidar");
        rutas.requestMatchers("/interno/v1/inventario/cambios-unidad/**")
                .hasAuthority("inventario.cambio_unidad.participar");
        rutas.requestMatchers(HttpMethod.POST, "/interno/v1/ventas-ajustes")
                .hasAuthority("inventario.salida_venta.registrar");
        rutas.requestMatchers(HttpMethod.GET, "/interno/v1/ventas-ajustes/salidas/*")
                .hasAuthority("inventario.salida_venta.consultar");
        rutas.requestMatchers(HttpMethod.POST, "/interno/v1/registro-control/documentos")
                .hasAuthority("inventario.registro_control.adjuntar");
        rutas.requestMatchers(HttpMethod.GET, "/interno/v1/sucursales/*/uso")
                .hasAuthority("inventario.sucursal.consultar_uso");
        rutas.requestMatchers(HttpMethod.PUT, "/interno/v1/aprovisionamiento/bodega")
                .hasAuthority("inventario.aprovisionamiento.ejecutar");
        rutas.requestMatchers("/interno/v1/reservas/ventas", "/interno/v1/reservas/ventas/**",
                        "/interno/v1/reservas/pedidos", "/interno/v1/reservas/pedidos/**")
                .hasAuthority("inventario.reserva_venta.gestionar");
        rutas.requestMatchers(HttpMethod.GET, "/interno/v1/bodegas/*", "/interno/v1/stock/disponible-fefo",
                "/interno/v1/stock/disponible-por-producto", "/interno/v1/unidades/*")
                .hasAuthority("inventario.disponibilidad.consultar");
        rutas.requestMatchers(HttpMethod.GET, "/interno/v1/valorizacion/**")
                .hasAuthority("inventario.costo.consultar");
        fuente(rutas, "inventario.fuente_reporte.consultar", "/interno/v1/fuentes-reporte/registro-control",
                "/interno/v1/fuentes-reporte/inventario-fisico");
        fuente(rutas, "inventario.kardex.consultar", "/interno/v1/kardex");
        fuente(rutas, "inventario.stock.consultar", "/interno/v1/stock/consolidado", "/interno/v1/existencias/corte");
        fuente(rutas, "inventario.reporte.consultar", "/interno/v1/reportes/auxiliar-inventario");
        fuente(rutas, "inventario.costo.consultar", "/interno/v1/reportes/valorizacion-actual/paginada");
        fuente(rutas, "inventario.bodega.consultar", "/interno/v1/bodegas");
        fuente(rutas, "inventario.parametro.consultar", "/interno/v1/maximos-minimos");
        fuente(rutas, "inventario.ubicacion.consultar", "/interno/v1/ubicaciones");
    }

    /** Las fuentes de reporte filtran por el alcance del usuario: sin usuario en el token no hay qué aplicar. */
    private static void fuente(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry rutas,
            String accion, String... patrones) {
        rutas.requestMatchers(HttpMethod.GET, patrones).access((autenticacion, contexto) -> {
            var actual = autenticacion.get();
            return new AuthorizationDecision(actual.getPrincipal() instanceof Sesion sesion && sesion.usuarioId() > 0
                    && actual.getAuthorities().stream().anyMatch(a -> accion.equals(a.getAuthority())));
        });
    }
}
