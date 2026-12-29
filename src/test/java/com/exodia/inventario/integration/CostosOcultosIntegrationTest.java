package com.exodia.inventario.integration;

import com.exodia.sesion.Sesion;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
class CostosOcultosIntegrationTest extends BaseIntegrationTest {
    private static final long EMPRESA = 7391;

    @Autowired private MockMvc mvc;

    private void sesionCon(String... acciones) {
        when(accesos.consultar(AUTORIZACION.substring(7))).thenReturn(Optional.of(com.exodia.sesion.prueba.SesionesDePrueba.conModulos(9L, EMPRESA, List.of(),
                Instant.now().plusSeconds(600), "COSTOS", "Empresa costos", false, Set.of(acciones),
                null, null, null, null)));
    }

    @Test
    void soloQuienVeCostosRecibeElValorDeLasExistencias() throws Exception {
        sesionCon("inventario.stock.consultar");
        mvc.perform(get("/api/v1/inventario/stock/consolidado/total").header("Authorization", AUTORIZACION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.contenedores").exists())
                .andExpect(jsonPath("$.datos.valorTotal").doesNotExist());

        sesionCon("inventario.stock.consultar", "inventario.costo.consultar");
        mvc.perform(get("/api/v1/inventario/stock/consolidado/total").header("Authorization", AUTORIZACION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.valorTotal").exists());
    }
}
