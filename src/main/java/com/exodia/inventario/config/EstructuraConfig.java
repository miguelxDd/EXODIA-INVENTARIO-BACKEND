package com.exodia.inventario.config;

import com.exodia.inventario.aplicacion.consulta.lectura.ResolutorLectura;
import com.exodia.inventario.aplicacion.consulta.lectura.ResolutorNodoEstructura;
import com.exodia.inventario.domain.enums.TipoNodo;
import com.exodia.inventario.domain.politica.EstrategiaCodigoEstructura;
import com.exodia.inventario.domain.politica.EstrategiaCodigoPorDefecto;
import com.exodia.inventario.domain.politica.PoliticaJerarquiaEstructura;
import com.exodia.inventario.domain.politica.PoliticaJerarquiaPorDefecto;
import com.exodia.inventario.repository.estructura.NodoEstructuraRepository;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;

@Configuration
public class EstructuraConfig {

    @Bean
    @ConditionalOnMissingBean
    public PoliticaJerarquiaEstructura politicaJerarquiaEstructura() {
        return new PoliticaJerarquiaPorDefecto();
    }

    @Bean
    @ConditionalOnMissingBean
    public EstrategiaCodigoEstructura estrategiaCodigoEstructura() {
        return new EstrategiaCodigoPorDefecto();
    }

    @Bean
    @Order(70)
    public ResolutorLectura resolutorZona(NodoEstructuraRepository repositorio) {
        return new ResolutorNodoEstructura(TipoNodo.ZONA, repositorio);
    }

    @Bean
    @Order(71)
    public ResolutorLectura resolutorPasillo(NodoEstructuraRepository repositorio) {
        return new ResolutorNodoEstructura(TipoNodo.PASILLO, repositorio);
    }

    @Bean
    @Order(72)
    public ResolutorLectura resolutorEstante(NodoEstructuraRepository repositorio) {
        return new ResolutorNodoEstructura(TipoNodo.ESTANTE, repositorio);
    }

    @Bean
    @Order(73)
    public ResolutorLectura resolutorNivel(NodoEstructuraRepository repositorio) {
        return new ResolutorNodoEstructura(TipoNodo.NIVEL, repositorio);
    }
}
