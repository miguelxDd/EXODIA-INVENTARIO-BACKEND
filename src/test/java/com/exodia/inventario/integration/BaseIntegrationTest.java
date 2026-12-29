package com.exodia.inventario.integration;

import com.exodia.sesion.ClienteAccesos;
import com.exodia.sesion.Sesion;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import java.util.List;
import java.util.Optional;
import java.time.Instant;
import static org.mockito.Mockito.when;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
public abstract class BaseIntegrationTest {

    private static final String TOKEN = "s".repeat(43);
    protected static final String AUTORIZACION = "Bearer " + TOKEN;

    @MockitoBean
    protected com.exodia.inventario.infraestructura.integracion.ProductoAdapter productoAdapter;

    @MockitoBean
    protected com.exodia.inventario.infraestructura.integracion.ComprasAdapter comprasAdapter;

    @MockitoBean
    protected com.exodia.inventario.infraestructura.integracion.TerceroAdapter terceroAdapter;

    @MockitoBean
    protected com.exodia.inventario.infraestructura.integracion.CanalEstructura canalEstructura;

    @MockitoBean
    protected ClienteAccesos accesos;

    protected static final com.exodia.inventario.domain.vo.Sucursal CASA_MATRIZ =
            new com.exodia.inventario.domain.vo.Sucursal(1L, "001", "Casa matriz", true,
                    com.exodia.inventario.domain.enums.EstadoSucursal.ACTIVA, 0);

    @org.junit.jupiter.api.BeforeEach
    void estructuraConCasaMatriz() {
        when(canalEstructura.sucursales(org.mockito.ArgumentMatchers.anyLong())).thenReturn(List.of(CASA_MATRIZ));
    }

    @org.springframework.beans.factory.annotation.Autowired
    private com.exodia.inventario.repository.catalogo.EmpresaRepository empresasReales;

    protected void autenticarComo(String token, long empresaId, String... modulos) {
        when(accesos.consultar(token)).thenReturn(Optional.of(
                com.exodia.sesion.prueba.SesionesDePrueba.conModulos(2L, empresaId, List.of(modulos), Instant.now().plusSeconds(600), null, null, false)));
    }

    protected void autenticarConEmpresa(String token, long empresaId, String codigo, String... modulos) {
        when(accesos.consultar(token)).thenReturn(Optional.of(com.exodia.sesion.prueba.SesionesDePrueba.conModulos(4L, empresaId, List.of(modulos),
                Instant.now().plusSeconds(600), codigo, "Empresa " + codigo, false)));
    }

    /** Otro usuario (id 3) de la misma empresa, con sus datos de empresa para pasar la verificación local. */
    protected void autenticarAprobador(String token) {
        var empresa = empresasReales.findById(empresaDelEscenario()).orElseThrow();
        when(accesos.consultar(token)).thenReturn(Optional.of(com.exodia.sesion.prueba.SesionesDePrueba.conModulos(3L, empresa.getId(), List.of("inventario"),
                Instant.now().plusSeconds(600), empresa.getCodigo(), empresa.getNombre(), false)));
    }

    protected long empresaDelEscenario() {
        return 1L;
    }

    protected void autenticarAdministrador(long empresaId) {
        var empresa = empresasReales.findById(empresaId).orElseThrow();
        when(accesos.consultar(TOKEN)).thenReturn(Optional.of(com.exodia.sesion.prueba.SesionesDePrueba.conModulos(1L, empresaId, List.of("inventario"),
                Instant.now().plusSeconds(600), empresa.getCodigo(), empresa.getNombre(), true)));
    }

    protected void autenticarEmpresa(long empresaId) {
        var empresa = empresasReales.findById(empresaId).orElse(null);
        when(accesos.consultar(TOKEN)).thenReturn(Optional.of(
                com.exodia.sesion.prueba.SesionesDePrueba.conModulos(1L, empresaId, List.of("inventario"), Instant.now().plusSeconds(600),
                        empresa == null ? null : empresa.getCodigo(), empresa == null ? null : empresa.getNombre(), false)));
    }

    // Un contenedor por JVM: el contexto de Spring se reutiliza entre clases y conserva su puerto.
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18-alpine")
            .withDatabaseName("exodia_inventario_test")
            .withUsername("exodia")
            .withPassword("exodia");

    static {
        postgres.start();
    }
}
