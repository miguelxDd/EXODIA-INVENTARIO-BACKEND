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

@Tag("integration")
class MigracionUnidadesIntegrationTest extends BaseIntegrationTest {

    private static final String BASE = "migracion_unidades";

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
    void rellenaLaUnidadDeLosDocumentosExistentes() throws Exception {
        try (Connection admin = conectar(postgres.getJdbcUrl()); Statement s = admin.createStatement()) {
            s.execute("DROP DATABASE IF EXISTS " + BASE);
            s.execute("CREATE DATABASE " + BASE);
        }
        flyway("450").migrate();
        try (Connection c = conectar(url()); Statement s = c.createStatement()) {
            s.executeUpdate("INSERT INTO inv_empresas (id, codigo, nombre) VALUES (1, 'E1', 'Uno')");
            s.executeUpdate("INSERT INTO inv_unidades (id, empresa_id, codigo, nombre) VALUES (1,1,'KG','Kilo'), (2,1,'LB','Libra')");
            s.executeUpdate("INSERT INTO inv_bodegas (id, empresa_id, codigo, nombre) VALUES (1,1,'B','Bodega')");
            s.executeUpdate("INSERT INTO inv_ubicaciones (id, bodega_id, codigo, nombre) VALUES (1,1,'U','U')");
            s.executeUpdate("INSERT INTO inv_contenedores (id, empresa_id, codigo_barras, producto_id, unidad_id, bodega_id, "
                    + "ubicacion_id, precio_unitario, estado_id) SELECT 1,1,'C1',7,1,1,1,1, id FROM inv_estados_contenedor WHERE codigo = 'DISPONIBLE'");
            s.executeUpdate("INSERT INTO inv_conteos_fisicos (id, empresa_id, numero_conteo, bodega_id) VALUES (1,1,'CNT1',1)");
            s.executeUpdate("INSERT INTO inv_conteo_lineas (id, conteo_fisico_id, contenedor_id, cantidad_sistema) VALUES (1,1,1,5)");
            s.executeUpdate("INSERT INTO inv_registros_merma (id, empresa_id, contenedor_id, cantidad_merma, tipo_merma, "
                    + "motivo_codigo) VALUES (1,1,1,1,'MANUAL','OTRO')");

            flyway("451").migrate();

            assertEquals("1", uno(s, "SELECT unidad_id FROM inv_conteo_lineas WHERE id = 1"));
            assertEquals("1", uno(s, "SELECT unidad_id FROM inv_registros_merma WHERE id = 1"));
            assertEquals("OTRA", uno(s, "SELECT magnitud FROM inv_unidades WHERE id = 1"));
        }
    }
}
