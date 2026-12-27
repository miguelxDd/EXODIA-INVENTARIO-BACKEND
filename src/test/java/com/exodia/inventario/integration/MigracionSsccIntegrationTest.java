package com.exodia.inventario.integration;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Tag("integration")
class MigracionSsccIntegrationTest extends BaseIntegrationTest {

    private static final String BASE = "migracion_sscc";

    private String url() {
        return postgres.getJdbcUrl().replaceFirst("/[^/?]+(\\?|$)", "/" + BASE + "$1");
    }

    private Flyway flyway(String objetivo) {
        return Flyway.configure().dataSource(url(), postgres.getUsername(), postgres.getPassword())
                .locations("classpath:db/migration").target(objetivo).load();
    }

    private String uno(Statement s, String sql) throws SQLException {
        try (ResultSet rs = s.executeQuery(sql)) {
            rs.next();
            return rs.getString(1);
        }
    }

    @Test
    void lasEmpresasExistentesSiguenSinEnlaceYLasNuevasLoTienen() throws Exception {
        try (Connection admin = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(),
                postgres.getPassword()); Statement s = admin.createStatement()) {
            s.execute("DROP DATABASE IF EXISTS " + BASE);
            s.execute("CREATE DATABASE " + BASE);
        }
        flyway("454").migrate();
        try (Connection c = DriverManager.getConnection(url(), postgres.getUsername(), postgres.getPassword());
             Statement s = c.createStatement()) {
            s.executeUpdate("INSERT INTO inv_empresas (id, codigo, nombre) VALUES (1,'E1','Uno'), (2,'E2','Dos')");
            s.executeUpdate("INSERT INTO inv_configuracion_empresa (empresa_id) VALUES (1)");

            flyway("456").migrate();

            assertEquals("2", uno(s, "SELECT count(*) FROM inv_configuracion_empresa WHERE NOT qr_como_enlace"));
            s.executeUpdate("INSERT INTO inv_empresas (id, codigo, nombre) VALUES (3,'E3','Tres')");
            s.executeUpdate("INSERT INTO inv_configuracion_empresa (empresa_id) VALUES (3)");
            assertEquals("t", uno(s, "SELECT qr_como_enlace FROM inv_configuracion_empresa WHERE empresa_id = 3"));
            assertEquals("0", uno(s, "SELECT digito_extension_sscc FROM inv_empresas WHERE id = 1"));
            assertThrows(SQLException.class,
                    () -> s.executeUpdate("UPDATE inv_empresas SET prefijo_gs1 = '123' WHERE id = 1"));
        }
    }
}
