package com.exodia.inventario.integration;

import com.exodia.sesion.prueba.TokensDePrueba;
import com.exodia.sesion.servicio.FuenteClaves;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Token delegado con el que Catálogo entra por las rutas internas. */
@TestConfiguration
class CanalDeCatalogo {
    private static final TokensDePrueba TOKENS = new TokensDePrueba();

    static String token(long empresa) {
        return TOKENS.delegado("catalogo", "inventario", empresa, 31, "inventario.unidad.consultar",
                "inventario.unidad.proyectar", "inventario.cambio_unidad.participar");
    }

    static String sinAcciones(long empresa) {
        return TOKENS.delegado("catalogo", "inventario", empresa, 31, "inventario.otra.accion");
    }

    @Bean
    @Primary
    FuenteClaves claves() {
        return TOKENS.claves();
    }
}
