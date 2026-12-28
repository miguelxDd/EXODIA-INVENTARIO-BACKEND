package com.exodia.inventario.integration;

import com.exodia.sesion.prueba.TokensDePrueba;
import com.exodia.sesion.servicio.FuenteClaves;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Tag("integration")
@AutoConfigureMockMvc
class VentaAjustePermisosIntegrationTest extends BaseIntegrationTest {
    private static final String VENTAS = "v".repeat(43);
    private static final String FACTURACION = "f".repeat(43);
    private static final String INVENTARIO = "i".repeat(43);
    private static final String RUTA = "/api/v1/ventas-ajustes";

    private static final TokensDePrueba TOKENS = new TokensDePrueba();

    @TestConfiguration
    static class Claves {
        @Bean
        @Primary
        FuenteClaves claves() {
            return TOKENS.claves();
        }
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private org.springframework.jdbc.core.JdbcTemplate jdbc;

    @BeforeEach
    void sesiones() {
        autenticarComo(VENTAS, 1L, "ventas");
        autenticarComo(FACTURACION, 1L, "facturacion");
        autenticarComo(INVENTARIO, 1L, "inventario");
    }

    private org.springframework.test.web.servlet.ResultActions crear(String token) throws Exception {
        return mockMvc.perform(post(RUTA).header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content("{}"));
    }

    private static void autorizado(org.springframework.test.web.servlet.ResultActions r) throws Exception {
        int estado = r.andReturn().getResponse().getStatus();
        org.junit.jupiter.api.Assertions.assertTrue(estado != 401 && estado != 403, "estado " + estado);
    }

    @Test
    void soloInventarioCreaElAjusteConSuSesion() throws Exception {
        autorizado(crear(INVENTARIO));
        crear(VENTAS).andExpect(status().isForbidden());
        crear(FACTURACION).andExpect(status().isForbidden());
        mockMvc.perform(post(RUTA).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void ventasSinElModuloNoUsaLasRutasPublicasYSuServicioSiLasInternas() throws Exception {
        jdbc.update("INSERT INTO inv_empresas (id, codigo, nombre) VALUES (7110, 'COB-7110', 'Empresa COB-7110') "
                + "ON CONFLICT DO NOTHING");
        jdbc.update("INSERT INTO inv_bodegas (empresa_id, codigo, nombre) VALUES (7110, 'B-PERM', 'Permisos') "
                + "ON CONFLICT DO NOTHING");
        jdbc.update("INSERT INTO inv_unidades (empresa_id, codigo, nombre, abreviatura) "
                + "VALUES (7110, 'U-PERM', 'Permisos', 'UP') ON CONFLICT DO NOTHING");
        long bodega = jdbc.queryForObject(
                "SELECT id FROM inv_bodegas WHERE empresa_id = 7110 AND codigo = 'B-PERM'", Long.class);
        long unidad = jdbc.queryForObject(
                "SELECT id FROM inv_unidades WHERE empresa_id = 7110 AND codigo = 'U-PERM'", Long.class);
        autenticarConEmpresa(VENTAS, 7110L, "COB-7110", "ventas");
        autenticarConEmpresa(FACTURACION, 7110L, "COB-7110", "facturacion");
        var lecturas = java.util.List.of(
                new Lectura("/inventario/stock/disponible-fefo?productoId=1&bodegaId=" + bodega,
                        "/stock/disponible-fefo?productoId=1&bodegaId=" + bodega, "inventario.disponibilidad.consultar", 200),
                new Lectura("/unidades/" + unidad, "/unidades/" + unidad, "inventario.disponibilidad.consultar", 200),
                new Lectura("/bodegas/" + bodega, "/bodegas/" + bodega, "inventario.disponibilidad.consultar", 200),
                new Lectura("/ventas-ajustes/salidas/987654", "/ventas-ajustes/salidas/987654",
                        "inventario.salida_venta.consultar", 404));

        for (var lectura : lecturas) {
            for (String sesion : new String[]{VENTAS, FACTURACION}) {
                mockMvc.perform(get("/api/v1" + lectura.publica()).header("Authorization", "Bearer " + sesion))
                        .andExpect(status().isForbidden());
            }
            String interna = "/interno/v1" + lectura.interna();
            mockMvc.perform(get(interna).header("Authorization", servicio("inventario", 7110, lectura.accion())))
                    .andExpect(status().is(lectura.estado()));
            mockMvc.perform(get(interna).header("Authorization", "Bearer " + INVENTARIO))
                    .andExpect(status().isUnauthorized());
            mockMvc.perform(get(interna).header("Authorization", servicio("facturacion", 7110, lectura.accion())))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get(interna).header("Authorization",
                            servicio("inventario", 7110, "inventario.registro_control.adjuntar")))
                    .andExpect(status().isForbidden());
        }
        for (String ruta : new String[]{"/interno/v1/ventas-ajustes", "/interno/v1/registro-control/documentos"}) {
            String accion = ruta.endsWith("documentos") ? "inventario.registro_control.adjuntar"
                    : "inventario.salida_venta.registrar";
            autorizado(mockMvc.perform(post(ruta).header("Authorization", servicio("inventario", 7110, accion))
                    .contentType(MediaType.APPLICATION_JSON).content("{}")));
            mockMvc.perform(post(ruta).header("Authorization", "Bearer " + VENTAS)
                    .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized());
        }
        String reservas = "/interno/v1/reservas/ventas/987654";
        mockMvc.perform(get(reservas).header("Authorization",
                        servicio("inventario", 7110, "inventario.reserva_venta.gestionar")))
                .andExpect(status().isOk());
        mockMvc.perform(get(reservas).header("Authorization",
                        servicio("inventario", 7110, "inventario.salida_venta.registrar")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get(reservas).header("Authorization", "Bearer " + VENTAS)).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/interno/v1/bodegas/" + bodega)
                        .header("Authorization", servicio("inventario", 999_999, "inventario.disponibilidad.consultar")))
                .andExpect(status().isNotFound());
    }

    @Test
    void ventasSoloVeLasSalidasDeLaEmpresaDeSuToken() throws Exception {
        for (long empresa : new long[]{7112, 7113}) {
            jdbc.update("INSERT INTO inv_empresas (id, codigo, nombre) VALUES (?, ?, 'Salidas') ON CONFLICT DO NOTHING",
                    empresa, "COB-" + empresa);
        }
        jdbc.update("INSERT INTO inv_salidas_venta (empresa_id, venta_id, origen, origen_id) "
                + "VALUES (7112, 55, 'inv_ajustes', ?) ON CONFLICT DO NOTHING", ajusteDeVenta());
        String ruta = "/interno/v1/ventas-ajustes/salidas/55";

        mockMvc.perform(get(ruta).header("Authorization",
                        servicio("inventario", 7112, "inventario.salida_venta.consultar")))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .jsonPath("$.datos.lineas[0].contenedores[0].numeroLote").value("L-55"));
        mockMvc.perform(get(ruta).header("Authorization",
                        servicio("inventario", 7113, "inventario.salida_venta.consultar")))
                .andExpect(status().isNotFound());
    }

    private long ajusteDeVenta() {
        jdbc.update("INSERT INTO inv_bodegas (empresa_id, codigo, nombre) VALUES (7112, 'B-S', 'Salidas')");
        long bodega = id("SELECT id FROM inv_bodegas WHERE empresa_id = 7112 AND codigo = 'B-S'");
        jdbc.update("INSERT INTO inv_unidades (empresa_id, codigo, nombre, abreviatura) VALUES (7112,'U-S','U','U')");
        long unidad = id("SELECT id FROM inv_unidades WHERE empresa_id = 7112 AND codigo = 'U-S'");
        long ubicacion = id("INSERT INTO inv_ubicaciones (bodega_id, codigo, nombre) VALUES (" + bodega
                + ", 'U-S', 'U') RETURNING id");
        long contenedor = id("INSERT INTO inv_contenedores (empresa_id, codigo_barras, producto_id, unidad_id, "
                + "bodega_id, ubicacion_id, numero_lote, estado_id) SELECT 7112, 'C-55', 1, " + unidad + ", " + bodega
                + ", " + ubicacion + ", 'L-55', MIN(id) FROM inv_estados_contenedor RETURNING id");
        long ajuste = id("INSERT INTO inv_ajustes (empresa_id, numero_ajuste, bodega_id, tipo_ajuste_id, estado) "
                + "SELECT 7112, 'VTA-55', " + bodega + ", MIN(id), 'APLICADO' FROM inv_tipos_ajuste RETURNING id");
        String movimiento = "INSERT INTO inv_operaciones (empresa_id, contenedor_id, codigo_barras, producto_id, "
                + "bodega_id, ubicacion_id, unidad_id, tipo_operacion_id, cantidad) SELECT 7112, " + contenedor
                + ", 'C-55', 1, " + bodega + ", " + ubicacion + ", " + unidad
                + ", id, %s FROM inv_tipos_operacion WHERE codigo = '%s' RETURNING id";
        id(movimiento.formatted("2", "RECEPCION"));
        long operacion = id(movimiento.formatted("-2", "AJUSTE_VENTA"));
        jdbc.update("INSERT INTO inv_ajuste_lineas (ajuste_id, contenedor_id, cantidad_anterior, cantidad_nueva, "
                + "cantidad_ajuste, precio_anterior, operacion_id, unidad_id) VALUES (?, ?, 2, 0, -2, 0, ?, ?)",
                ajuste, contenedor, operacion, unidad);
        return ajuste;
    }

    private long id(String sql) {
        return jdbc.queryForObject(sql, Long.class);
    }

    private record Lectura(String publica, String interna, String accion, int estado) {}

    private static String servicio(String audiencia, long empresa, String accion) {
        return "Bearer " + TOKENS.delegado("ventas", audiencia, empresa, 31, accion);
    }
}
