package com.exodia.inventario.config;

import com.exodia.inventario.aplicacion.acceso.AlcanceBodegas;
import com.exodia.inventario.aplicacion.acceso.PoliticaAlcanceBodegasPorDefecto;
import com.exodia.inventario.domain.politica.PoliticaAlcanceBodegas;
import com.exodia.inventario.infraestructura.integracion.EstructuraEmpresa;
import com.exodia.inventario.interfaz.rest.acceso.InterceptorAlcanceBodegas;
import com.exodia.inventario.repository.acceso.BodegaDeRecursoRepository;
import com.exodia.sesion.autorizacion.AlcanceActual;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class AlcanceBodegasConfig {

    @Bean
    @ConditionalOnMissingBean
    public PoliticaAlcanceBodegas politicaAlcanceBodegas(AlcanceActual alcance, BodegaDeRecursoRepository bodegas,
                                                         EstructuraEmpresa estructura) {
        return new PoliticaAlcanceBodegasPorDefecto(alcance, bodegas, estructura);
    }

    // El proveedor evita el ciclo entre la configuración web y la política.
    @Bean
    public WebMvcConfigurer alcanceBodegasWeb(ObjectProvider<AlcanceBodegas> alcance) {
        return new WebMvcConfigurer() {
            @Override
            public void addInterceptors(InterceptorRegistry registro) {
                alcance.ifAvailable(a -> registro.addInterceptor(new InterceptorAlcanceBodegas(a))
                        .addPathPatterns("/api/**", "/interno/**"));
            }
        };
    }
}
