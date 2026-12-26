package com.exodia.inventario.integration;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

@Tag("integration")
class MigracionEstructuraIntegrationTest {

    private static final String BASE = "migracion_estructura";

    private String url(String base) {
        return BaseIntegrationTest.postgres.getJdbcUrl().replaceFirst("/[^/?]+(\\?|$)", "/" + base + "$1");
    }

    private Connection conectar(String base) throws SQLException {
        return DriverManager.getConnection(url(base), BaseIntegrationTest.postgres.getUsername(),
                BaseIntegrationTest.postgres.getPassword());
    }

    private Flyway flyway(String objetivo) {
        return Flyway.configure().dataSource(url(BASE), BaseIntegrationTest.postgres.getUsername(),
                BaseIntegrationTest.postgres.getPassword()).locations("classpath:db/migration").target(objetivo).load();
    }

    private void ubicacion(Statement s, long bodega, String codigo, String zona, String pasillo, String estante,
                           String nivel) throws SQLException {
        s.executeUpdate("INSERT INTO inv_ubicaciones (bodega_id, codigo, nombre, zona, pasillo, estante, nivel) VALUES ("
                + bodega + ", '" + codigo + "', '" + codigo + "', " + literal(zona) + ", " + literal(pasillo) + ", "
                + literal(estante) + ", " + literal(nivel) + ")");
    }

    private String literal(String valor) {
        return valor == null ? "NULL" : "'" + valor + "'";
    }

    private List<String> consultar(Connection c, String sql) throws SQLException {
        List<String> filas = new ArrayList<>();
        try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery(sql)) {
            while (rs.next()) filas.add(rs.getString(1));
        }
        return filas;
    }

    @Test
    void creaNodosDesdeLosTextosExistentesYEnlazaCadaUbicacion() throws Exception {
        try (Connection admin = conectar(BaseIntegrationTest.postgres.getDatabaseName());
             Statement s = admin.createStatement()) {
            s.execute("DROP DATABASE IF EXISTS " + BASE);
            s.execute("CREATE DATABASE " + BASE);
        }
        flyway("417").migrate();
        try (Connection c = conectar(BASE); Statement s = c.createStatement()) {
            s.executeUpdate("INSERT INTO inv_empresas (id, codigo, nombre) VALUES (1, 'E1', 'Uno'), (2, 'E2', 'Dos')");
            s.executeUpdate("INSERT INTO inv_bodegas (id, empresa_id, codigo, nombre) VALUES "
                    + "(10, 1, 'B1', 'Central'), (11, 1, 'B2', 'Norte'), (20, 2, 'B1', 'Otra')");
            ubicacion(s, 10, "U1", "A", "01", "02", "3");
            ubicacion(s, 10, "U2", "a", "P01", "E02", "4");
            ubicacion(s, 10, "U3", "A", null, "05", "2");
            ubicacion(s, 10, "U4", null, "01", null, "7");
            ubicacion(s, 10, "U5", "B", null, null, "1");
            ubicacion(s, 10, "U6", null, null, null, null);
            ubicacion(s, 10, "U7", "  ", "", null, null);
            ubicacion(s, 10, "U8", "--", null, null, null);
            ubicacion(s, 11, "U1", "A", "01", null, null);
            ubicacion(s, 20, "U1", "A", "01", null, null);

            flyway("418").migrate();

            assertEquals(List.of("ZA", "ZA-P01", "ZA-P01-E02", "ZA-P01-E02-N3", "ZA-P01-E02-N4", "ZA-E05", "ZA-E05-N2",
                            "P01", "ZB").stream().sorted().toList(),
                    consultar(c, "SELECT codigo FROM inv_nodos_estructura WHERE bodega_id = 10 ORDER BY codigo")
                            .stream().sorted().toList());
            assertEquals(List.of("ZA-P01-E02-N3", "ZA-P01-E02-N4", "ZA-E05-N2", "P01", "ZB"),
                    consultar(c, "SELECT n.codigo FROM inv_ubicaciones u JOIN inv_nodos_estructura n ON n.id = u.nodo_id "
                            + "WHERE u.bodega_id = 10 ORDER BY u.codigo"));
            assertEquals(List.of("U6", "U7", "U8"),
                    consultar(c, "SELECT codigo FROM inv_ubicaciones WHERE bodega_id = 10 AND nodo_id IS NULL ORDER BY codigo"));

            assertEquals(List.of("ZONA", "PASILLO", "ESTANTE", "NIVEL"),
                    consultar(c, "SELECT tipo FROM inv_nodos_estructura WHERE bodega_id = 10 AND codigo IN "
                            + "('ZA', 'ZA-P01', 'ZA-P01-E02', 'ZA-P01-E02-N3') ORDER BY length(codigo)"));
            assertEquals(List.of("B1-ZA-P01-E02-N3"), consultar(c,
                    "SELECT codigo_barras FROM inv_nodos_estructura WHERE bodega_id = 10 AND codigo = 'ZA-P01-E02-N3'"));
            assertEquals(List.of("A", "01"), consultar(c, "SELECT nombre FROM inv_nodos_estructura WHERE bodega_id = 10 "
                    + "AND codigo IN ('ZA', 'ZA-P01') ORDER BY length(codigo)"));
            assertEquals(List.of("ZA-P01"), consultar(c,
                    "SELECT n.codigo FROM inv_ubicaciones u JOIN inv_nodos_estructura n ON n.id = u.nodo_id "
                            + "WHERE u.bodega_id = 11"));
            assertEquals(List.of("B2-ZA-P01"), consultar(c,
                    "SELECT codigo_barras FROM inv_nodos_estructura WHERE bodega_id = 11 AND codigo = 'ZA-P01'"));
            assertEquals(List.of("ZA", "ZA-P01"), consultar(c,
                    "SELECT codigo FROM inv_nodos_estructura WHERE empresa_id = 2 ORDER BY codigo"));

            assertEquals(List.of("a", "P01", "E02", "4"), consultar(c,
                    "SELECT unnest(ARRAY[zona, pasillo, estante, nivel]) FROM inv_ubicaciones WHERE bodega_id = 10 AND codigo = 'U2'"),
                    "los textos originales no se tocan");
            assertEquals(List.of("ZA-P01"), consultar(c, "SELECT p.codigo FROM inv_nodos_estructura n JOIN inv_nodos_estructura p "
                    + "ON p.id = n.padre_id WHERE n.bodega_id = 10 AND n.codigo = 'ZA-P01-E02'"));
            assertNull(consultar(c, "SELECT padre_id FROM inv_nodos_estructura WHERE bodega_id = 10 AND codigo = 'ZA'").get(0));
            assertEquals(List.of("9"), consultar(c, "SELECT count(*) FROM inv_nodos_estructura WHERE bodega_id = 10"));
        }
    }
}
