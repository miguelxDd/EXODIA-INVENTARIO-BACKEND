package com.exodia.inventario.config;

import com.exodia.inventario.domain.politica.EstrategiaMermaSugerida;
import com.exodia.inventario.domain.politica.MermaPorPorcentaje;
import com.exodia.inventario.domain.politica.MetodoValuacion;
import com.exodia.inventario.domain.politica.PromedioPonderado;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class CosteoConfig {

    @Bean
    MetodoValuacion promedioPonderado() {
        return new PromedioPonderado();
    }

    @Bean
    EstrategiaMermaSugerida mermaSugerida() {
        return new MermaPorPorcentaje();
    }
}
