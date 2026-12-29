package com.exodia.inventario.integration;

import com.exodia.sesion.prueba.PermisosHeredadosBase;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.Map;

@SpringBootTest
@ActiveProfiles("test")
class PermisosHeredadosTest extends PermisosHeredadosBase {
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18-alpine");

    static {
        postgres.start();
    }

    @Override
    protected Map<String, String> variables() {
        return Map.of("recurso", "bodegas", "formato", "png");
    }
}
