package com.exodia.inventario.config;

import com.exodia.inventario.aplicacion.consulta.alcance.AlcanceExistencias;
import com.exodia.inventario.aplicacion.consulta.alcance.AlcanceNodoFabrica;
import com.exodia.inventario.domain.enums.TipoNodo;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AlcanceConfig {

    @Bean
    public AlcanceExistencias alcanceZona(AlcanceNodoFabrica fabrica) {
        return fabrica.de(TipoNodo.ZONA);
    }

    @Bean
    public AlcanceExistencias alcancePasillo(AlcanceNodoFabrica fabrica) {
        return fabrica.de(TipoNodo.PASILLO);
    }

    @Bean
    public AlcanceExistencias alcanceEstante(AlcanceNodoFabrica fabrica) {
        return fabrica.de(TipoNodo.ESTANTE);
    }

    @Bean
    public AlcanceExistencias alcanceNivel(AlcanceNodoFabrica fabrica) {
        return fabrica.de(TipoNodo.NIVEL);
    }
}
