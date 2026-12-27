package com.exodia.inventario.config;

import com.exodia.inventario.aplicacion.comando.InicializadorBodega;
import com.exodia.inventario.aplicacion.comando.impl.InicializadorBodegaPorDefecto;
import com.exodia.inventario.repository.catalogo.UbicacionRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class BodegaConfig {

    @Bean
    @ConditionalOnMissingBean
    public InicializadorBodega inicializadorBodega(UbicacionRepository ubicaciones) {
        return new InicializadorBodegaPorDefecto(ubicaciones);
    }
}
