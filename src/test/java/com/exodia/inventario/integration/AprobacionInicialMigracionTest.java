package com.exodia.inventario.integration;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

@Tag("integration")
class AprobacionInicialMigracionTest {

    private static final String BASE = "aprobacion_inicial";

    @Test
    void lasEmpresasAnterioresSiguenSinAprobacionYLasNuevasLaPiden() {
        var servidor = BaseIntegrationTest.postgres;
        new JdbcTemplate(new DriverManagerDataSource(servidor.getJdbcUrl(), servidor.getUsername(),
                servidor.getPassword())).execute("CREATE DATABASE " + BASE);
        String url = servidor.getJdbcUrl().replace("/" + servidor.getDatabaseName(), "/" + BASE);
        var jdbc = new JdbcTemplate(new DriverManagerDataSource(url, servidor.getUsername(), servidor.getPassword()));

        migrar(url, "468");
        jdbc.update("INSERT INTO inv_empresas (id, codigo, nombre) VALUES (1, 'A', 'Antigua')");
        migrar(url, "469");
        jdbc.update("INSERT INTO inv_empresas (id, codigo, nombre) VALUES (2, 'N', 'Nueva')");
        jdbc.update("INSERT INTO inv_configuracion_empresa (empresa_id) VALUES (2)");

        assertEquals("NUNCA", modo(jdbc, 1));
        assertEquals("SIEMPRE", modo(jdbc, 2));
    }

    private static void migrar(String url, String hasta) {
        var servidor = BaseIntegrationTest.postgres;
        Flyway.configure().dataSource(url, servidor.getUsername(), servidor.getPassword())
                .locations("classpath:db/migration").target(hasta).load().migrate();
    }

    private static String modo(JdbcTemplate jdbc, long empresa) {
        return jdbc.queryForObject("SELECT ajuste_aprobacion FROM inv_configuracion_empresa WHERE empresa_id = ?",
                String.class, empresa);
    }
}
