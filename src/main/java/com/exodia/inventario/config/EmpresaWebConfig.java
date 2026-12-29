package com.exodia.inventario.config;

import com.exodia.inventario.infraestructura.integracion.EmpresaGs1Adapter;
import com.exodia.inventario.aplicacion.comando.EmpresaInventario;
import com.exodia.inventario.aplicacion.comando.ProyeccionGs1;
import com.exodia.sesion.Sesion;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@RequiredArgsConstructor
public class EmpresaWebConfig implements WebMvcConfigurer {
    private final EmpresaInventario empresas;
    private final ProyeccionGs1 gs1;
    private final EmpresaGs1Adapter configuracion;

    private void exigirProyectada(long empresaId) {
        if (!empresas.proyectada(empresaId)) {
            configuracion.identidad(empresaId)
                    .ifPresent(e -> empresas.proyectar(empresaId, e.codigo(), e.nombre()));
        }
        empresas.exigirActiva(empresaId);
    }

    @Override
    public void addInterceptors(InterceptorRegistry registro) {
        registro.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest peticion, HttpServletResponse respuesta, Object handler) {
                var auth = SecurityContextHolder.getContext().getAuthentication();
                if (auth == null || !auth.isAuthenticated() || !(auth.getPrincipal() instanceof Sesion sesion)) {
                    respuesta.setStatus(401);
                    return false;
                }
                // Un token de servicio no trae los datos de la empresa: solo vale una ya proyectada y activa.
                if (sesion.origen().tipo() == Sesion.Origen.Tipo.USUARIO) empresas.verificar(sesion);
                else exigirProyectada(sesion.empresaId());
                gs1.sincronizar(sesion.empresaId());
                return true;
            }
        }).addPathPatterns("/api/**", "/interno/**")
                // Una empresa que nunca usó Inventario no tiene bodegas: la respuesta es vacía, no 404.
                .excludePathPatterns("/interno/v1/sucursales/**");
    }
}
