package com.exodia.inventario.config;

import com.exodia.inventario.domain.politica.OrdenSalidaFefo;
import com.exodia.inventario.domain.politica.OrdenSalidaFifo;
import com.exodia.inventario.domain.politica.PoliticaLoteVendible;
import com.exodia.inventario.domain.politica.PoliticaLoteVendiblePorDefecto;
import com.exodia.inventario.domain.politica.PoliticaOrdenSalida;
import com.exodia.inventario.domain.politica.PoliticaUbicacionDespachable;
import com.exodia.inventario.domain.politica.PoliticaUbicacionDespachablePorDefecto;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SalidaConfig {

    @Bean
    public PoliticaOrdenSalida ordenSalidaFefo() {
        return new OrdenSalidaFefo();
    }

    @Bean
    public PoliticaOrdenSalida ordenSalidaFifo() {
        return new OrdenSalidaFifo();
    }

    @Bean
    @ConditionalOnMissingBean
    public PoliticaUbicacionDespachable politicaUbicacionDespachable() {
        return new PoliticaUbicacionDespachablePorDefecto();
    }

    @Bean
    @ConditionalOnMissingBean
    public PoliticaLoteVendible politicaLoteVendible() {
        return new PoliticaLoteVendiblePorDefecto();
    }
}
