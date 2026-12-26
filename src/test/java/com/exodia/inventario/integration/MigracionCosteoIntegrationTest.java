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
class MigracionCosteoIntegrationTest extends BaseIntegrationTest {

    private static final String BASE = "migracion_costeo";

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
    void valorizaElHistoricoEnOrdenYNumeraElRegistro() throws Exception {
        try (Connection admin = conectar(postgres.getJdbcUrl()); Statement s = admin.createStatement()) {
            s.execute("DROP DATABASE IF EXISTS " + BASE);
            s.execute("CREATE DATABASE " + BASE);
        }
        flyway("420").migrate();
        try (Connection c = conectar(url()); Statement s = c.createStatement()) {
            s.executeUpdate("INSERT INTO inv_empresas (id, codigo, nombre) VALUES (1, 'E1', 'Uno')");
            s.executeUpdate("INSERT INTO inv_bodegas (id, empresa_id, codigo, nombre) VALUES (1, 1, 'B', 'B')");
            s.executeUpdate("INSERT INTO inv_ubicaciones (id, bodega_id, codigo, nombre) VALUES (1, 1, 'U', 'U')");
            s.executeUpdate("INSERT INTO inv_unidades (id, empresa_id, codigo, nombre, abreviatura) VALUES (1, 1, 'U', 'U', 'U')");
            s.executeUpdate("""
                    INSERT INTO inv_contenedores (id, empresa_id, codigo_barras, producto_id, unidad_id, bodega_id,
                        ubicacion_id, precio_unitario, estado_id)
                    SELECT g, 1, 'C' || g, 7, 1, 1, 1, g * 2, (SELECT id FROM inv_estados_contenedor WHERE codigo = 'DISPONIBLE')
                    FROM generate_series(1, 2) g""");
            movimiento(s, 1, 1, "RECEPCION", "10", "2");
            movimiento(s, 2, 2, "RECEPCION", "10", "4");
            movimiento(s, 3, 1, "PICKING", "-5", "2");
            movimiento(s, 4, 1, "SALIDA_MOVIMIENTO", "-5", "2");
            movimiento(s, 5, 1, "ENTRADA_MOVIMIENTO", "5", "2");

            flyway("424").migrate();

            assertEquals("15|45", uno(s, "SELECT round(cantidad) || '|' || round(importe) FROM inv_costos_producto"));
            assertEquals("-15", uno(s, "SELECT round(importe) FROM inv_costos_operacion WHERE operacion_id = 3"));
            assertEquals("1,2,3", uno(s, "SELECT string_agg(correlativo::text, ',' ORDER BY operacion_id) FROM inv_registro_control"));
        }
    }

    private void movimiento(Statement s, long id, long contenedor, String tipo, String cantidad, String precio)
            throws SQLException {
        s.executeUpdate("""
                INSERT INTO inv_operaciones (id, empresa_id, contenedor_id, codigo_barras, producto_id, bodega_id,
                    ubicacion_id, unidad_id, tipo_operacion_id, cantidad, precio_unitario)
                SELECT %d, 1, %d, 'C%d', 7, 1, 1, 1, id, %s, %s FROM inv_tipos_operacion WHERE codigo = '%s'
                """.formatted(id, contenedor, contenedor, cantidad, precio, tipo));
    }
}
