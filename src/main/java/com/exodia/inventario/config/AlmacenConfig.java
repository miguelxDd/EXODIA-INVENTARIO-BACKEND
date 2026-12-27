package com.exodia.inventario.config;

import com.exodia.inventario.domain.politica.almacen.MatrizTiposUbicacion;
import com.exodia.inventario.domain.politica.almacen.MatrizZonas;
import com.exodia.inventario.domain.politica.almacen.PoliticaTiposUbicacion;
import com.exodia.inventario.domain.politica.almacen.PoliticaZonas;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AlmacenConfig {

    @Bean
    @ConditionalOnMissingBean
    public PoliticaZonas politicaZonas() {
        return new MatrizZonas();
    }

    @Bean
    @ConditionalOnMissingBean
    public PoliticaTiposUbicacion politicaTiposUbicacion() {
        return new MatrizTiposUbicacion();
    }
}
