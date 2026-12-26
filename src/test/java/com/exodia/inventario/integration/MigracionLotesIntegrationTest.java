package com.exodia.inventario.integration;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("integration")
class MigracionLotesIntegrationTest extends BaseIntegrationTest {

    private static final String BASE = "migracion_lotes";

    private String url() {
        return postgres.getJdbcUrl().replaceFirst("/[^/?]+(\\?|$)", "/" + BASE + "$1");
    }

    private Flyway flyway(String objetivo) {
        return Flyway.configure().dataSource(url(), postgres.getUsername(), postgres.getPassword())
                .locations("classpath:db/migration").target(objetivo).load();
    }

    private Connection conectar(String url) throws SQLException {
        return DriverManager.getConnection(url, postgres.getUsername(), postgres.getPassword());
    }

    private String uno(Statement s, String sql) throws SQLException {
        try (ResultSet rs = s.executeQuery(sql)) {
            rs.next();
            return rs.getString(1);
        }
    }

    @Test
    void fusionaRepetidosIgualesYSeDetieneSiDifieren() throws Exception {
        try (Connection admin = conectar(postgres.getJdbcUrl()); Statement s = admin.createStatement()) {
            s.execute("DROP DATABASE IF EXISTS " + BASE);
            s.execute("CREATE DATABASE " + BASE);
        }
        flyway("419").migrate();
        try (Connection c = conectar(url()); Statement s = c.createStatement()) {
            s.executeUpdate("INSERT INTO inv_empresas (id, codigo, nombre) VALUES (1, 'E1', 'Uno')");
            s.executeUpdate("INSERT INTO inv_lotes (id, empresa_id, numero_lote, producto_id, fecha_vencimiento) VALUES "
                    + "(1, 1, 'IGUAL', 7, NULL), (2, 1, 'IGUAL', 7, '2030-01-01'), "
                    + "(3, 1, 'DISTINTO', 7, '2030-01-01'), (4, 1, 'DISTINTO', 7, '2031-01-01')");

            FlywayException error = assertThrows(FlywayException.class, () -> flyway("420").migrate());
            assertTrue(error.getMessage().contains("DISTINTO"), error.getMessage());

            s.executeUpdate("UPDATE inv_lotes SET numero_lote = 'DISTINTO-B' WHERE id = 4");
            flyway("420").migrate();

            assertEquals("3", uno(s, "SELECT COUNT(*) FROM inv_lotes"));
            assertEquals("2030-01-01", uno(s, "SELECT fecha_vencimiento FROM inv_lotes WHERE id = 1"));
        }
    }
}
