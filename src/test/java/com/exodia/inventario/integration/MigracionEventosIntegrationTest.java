package com.exodia.inventario.integration;

import com.exodia.mensajeria.SerializadorEventos;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.*;

@Tag("integration")
class MigracionEventosIntegrationTest extends BaseIntegrationTest {

    private static final String BASE = "migracion_eventos";

    private String url() {
        return postgres.getJdbcUrl().replaceFirst("/[^/?]+(\\?|$)", "/" + BASE + "$1");
    }

    private Flyway flyway(String objetivo) {
        return Flyway.configure().dataSource(url(), postgres.getUsername(), postgres.getPassword())
                .locations("classpath:db/migration").target(objetivo).load();
    }

    @Test
    void lasDiferenciasSinEntregarPasanAlOutboxDeRabbitSinTocarElHttp() throws Exception {
        try (Connection admin = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(),
                postgres.getPassword()); Statement s = admin.createStatement()) {
            s.execute("DROP DATABASE IF EXISTS " + BASE);
            s.execute("CREATE DATABASE " + BASE);
        }
        flyway("456").migrate();
        try (Connection c = DriverManager.getConnection(url(), postgres.getUsername(), postgres.getPassword());
             Statement s = c.createStatement()) {
            s.executeUpdate("INSERT INTO inv_empresas (id, codigo, nombre) VALUES (1,'E1','Uno')");
            s.executeUpdate("""
                    INSERT INTO inv_eventos_outbox (empresa_id, aggregate_type, aggregate_id, event_type, payload_json, estado)
                    VALUES (1,'Conciliacion',1,'inventario.conciliacion.diferencia','{"totalDiferencias":2,"diferencias":[]}','PENDIENTE'),
                           (1,'Conciliacion',1,'inventario.conciliacion.diferencia','{"totalDiferencias":9}','PUBLICADO'),
                           (1,'Ajuste',5,'inventario.stock.ajustado','{}','PENDIENTE')
                    """);

            flyway("457").migrate();

            try (var rs = s.executeQuery("SELECT contenido FROM inv_outbox")) {
                assertTrue(rs.next());
                var evento = new SerializadorEventos().leer(rs.getString(1).getBytes(StandardCharsets.UTF_8));
                assertEquals("inventario.conciliacion.diferencia", evento.tipo());
                assertEquals(1, evento.empresaId());
                assertEquals("2", evento.datos().get("totalDiferencias").toString());
                assertFalse(rs.next());
            }
            try (var rs = s.executeQuery("SELECT count(*) FROM inv_eventos_outbox WHERE estado = 'PENDIENTE'")) {
                rs.next();
                assertEquals(2, rs.getInt(1));
            }
        }
    }
}
