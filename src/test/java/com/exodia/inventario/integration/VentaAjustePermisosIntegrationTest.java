package com.exodia.inventario.integration;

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
    void ventasEInventarioPuedenCrearElAjusteYOtrosModulosNo() throws Exception {
        autorizado(crear(VENTAS));
        autorizado(crear(INVENTARIO));
        crear(FACTURACION).andExpect(status().isForbidden());
        mockMvc.perform(post(RUTA).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void ventasLeeLoQueNecesitaYNadaMas() throws Exception {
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
        var lecturas = java.util.Map.of(
                "/api/v1/inventario/stock/disponible-fefo?productoId=1&bodegaId=" + bodega, 200,
                "/api/v1/unidades/" + unidad, 200,
                "/api/v1/bodegas/" + bodega, 200,
                RUTA + "/salidas/987654", 404);

        for (var lectura : lecturas.entrySet()) {
            mockMvc.perform(get(lectura.getKey()).header("Authorization", "Bearer " + VENTAS))
                    .andExpect(status().is(lectura.getValue()));
            mockMvc.perform(get(lectura.getKey()).header("Authorization", "Bearer " + FACTURACION))
                    .andExpect(status().isForbidden());
        }
        mockMvc.perform(get("/api/v1/bodegas").header("Authorization", "Bearer " + VENTAS))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/inventario/stock/consolidado").header("Authorization", "Bearer " + VENTAS))
                .andExpect(status().isForbidden());
    }
}
