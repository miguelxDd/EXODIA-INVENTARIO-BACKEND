package com.exodia.inventario.config;

import com.exodia.inventario.domain.politica.PoliticaUbicacionReservable;
import com.exodia.inventario.domain.politica.PoliticaUbicacionReservablePorDefecto;
import com.exodia.inventario.domain.politica.almacen.PoliticaZonas;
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
    public PoliticaUbicacionDespachable politicaUbicacionDespachable(PoliticaZonas zonas) {
        return new PoliticaUbicacionDespachablePorDefecto(zonas);
    }

    @Bean
    @ConditionalOnMissingBean
    public PoliticaUbicacionReservable politicaUbicacionReservable(PoliticaZonas zonas) {
        return new PoliticaUbicacionReservablePorDefecto(zonas);
    }

    @Bean
    @ConditionalOnMissingBean
    public PoliticaLoteVendible politicaLoteVendible() {
        return new PoliticaLoteVendiblePorDefecto();
    }
}
