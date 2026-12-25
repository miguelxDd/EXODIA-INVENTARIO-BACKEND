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
    void ventasNoPuedeConsultarLasSalidas() throws Exception {
        mockMvc.perform(get(RUTA + "/salidas/1").header("Authorization", "Bearer " + VENTAS))
                .andExpect(status().isForbidden());
        mockMvc.perform(get(RUTA + "/salidas/1").header("Authorization", "Bearer " + FACTURACION))
                .andExpect(status().isForbidden());
    }
}
