package com.exodia.inventario.integration;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

@Tag("integration")
class RestriccionSucursalMigracionTest {

    private static final String BASE = "restriccion_sucursal";

    @Test
    void seExigeSoloCuandoYaNoQuedanBodegasSinSucursal() throws Exception {
        var servidor = BaseIntegrationTest.postgres;
        new JdbcTemplate(new DriverManagerDataSource(servidor.getJdbcUrl(), servidor.getUsername(),
                servidor.getPassword())).execute("CREATE DATABASE " + BASE);
        String url = servidor.getJdbcUrl().replace("/" + servidor.getDatabaseName(), "/" + BASE);
        var jdbc = new JdbcTemplate(new DriverManagerDataSource(url, servidor.getUsername(), servidor.getPassword()));

        migrar(url, "classpath:db/migration");
        jdbc.update("INSERT INTO inv_empresas (id, codigo, nombre) VALUES (1, 'E', 'E')");
        jdbc.update("INSERT INTO inv_bodegas (empresa_id, codigo, nombre) VALUES (1, 'B', 'B')");

        migrar(url, "classpath:db/migration", "classpath:db/restricciones");
        assertEquals("YES", admiteNulo(jdbc));

        jdbc.update("UPDATE inv_bodegas SET sucursal_id = 1");
        // La marca de tiempo de Flyway tiene resolución de un segundo.
        Thread.sleep(1100);
        migrar(url, "classpath:db/migration", "classpath:db/restricciones");
        assertEquals("NO", admiteNulo(jdbc));
    }

    private static void migrar(String url, String... rutas) {
        var servidor = BaseIntegrationTest.postgres;
        Flyway.configure().dataSource(url, servidor.getUsername(), servidor.getPassword()).locations(rutas)
                .load().migrate();
    }

    private static String admiteNulo(JdbcTemplate jdbc) {
        return jdbc.queryForObject("""
                SELECT is_nullable FROM information_schema.columns
                WHERE table_name = 'inv_bodegas' AND column_name = 'sucursal_id'
                """, String.class);
    }
}
