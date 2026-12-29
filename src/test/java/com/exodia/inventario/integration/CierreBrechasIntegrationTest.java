package com.exodia.inventario.integration;

import com.exodia.inventario.domain.modelo.catalogo.Empresa;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.stream.StreamSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Tag("integration")
class CierreBrechasIntegrationTest extends AlmacenIntegrationBase {

    @BeforeEach
    void preparar() throws Exception {
        prepararEscenario("CIE");
    }

    @Test
    void porVencerSinDiasUsaLosDeLaEmpresa() throws Exception {
        String lote = codigo("L");
        recibirEn(ubicacionId, 4201, 5, ",\"numeroLote\":\"" + lote + "\",\"fechaVencimiento\":\""
                + LocalDate.now().plusDays(60) + "\"", null).andExpect(status().isCreated());

        parchar("/api/v1/configuracion-empresa", "{\"diasAlertaVencimiento\":90}").andExpect(status().isOk());
        assertTrue(porVencer("", lote));
        assertFalse(porVencer("?dias=30", lote));
        parchar("/api/v1/configuracion-empresa", "{\"diasAlertaVencimiento\":40}").andExpect(status().isOk());
        assertFalse(porVencer("", lote));
    }

    @Test
    void elCodigoDesconocidoSeExplicaSinTecnicismos() throws Exception {
        recibirEn(ubicacionId, 4202, 1, ",\"codigoBarras\":\"NO-EXISTE-1\"", null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje")
                        .value("No se encontró el contenedor con el código de barras NO-EXISTE-1"));
    }

    @Test
    void unaUbicacionDesactivadaSeLeePeroNoSeOfrece() throws Exception {
        long baja = ubicacion("");
        pedir(delete("/api/v1/ubicaciones/{id}/desactivar", baja), null).andExpect(status().isNoContent());

        assertFalse(contiene(datos(consultar("/api/v1/ubicaciones?bodegaId={b}", bodegaId)), baja));
        JsonNode todas = datos(consultar("/api/v1/ubicaciones?bodegaId={b}&incluirInactivas=true", bodegaId));
        assertTrue(contiene(todas, baja));
        assertFalse(datos(consultar("/api/v1/ubicaciones/{id}", baja)).get("activo").asBoolean());
        assertTrue(datos(consultar("/api/v1/ubicaciones/{id}", ubicacionId)).get("activo").asBoolean());
        assertFalse(contiene(datos(consultar("/api/v1/ubicaciones/buscar?bodegaId={b}&tamanio=200", bodegaId))
                .get("contenido"), baja));
        parchar("/api/v1/ubicaciones/{id}", "{\"nombre\":\"Otra\"}", baja).andExpect(status().isNotFound());
    }

    @Test
    void noSeDesactivaUnaBodegaConOrdenesDeCompraAbiertas() throws Exception {
        String codigoBodega = codigo("BO");
        long bodega = datos(enviar("/api/v1/bodegas", "{\"codigo\":\"%s\",\"nombre\":\"%s\"}"
                .formatted(codigoBodega, codigoBodega)).andExpect(status().isCreated())).path("id").asLong();
        org.mockito.Mockito.when(comprasAdapter.ordenesAbiertas(org.mockito.ArgumentMatchers.anyLong(),
                org.mockito.ArgumentMatchers.eq(bodega)))
                .thenReturn(java.util.List.of("OC-000007"));
        String error = pedir(delete("/api/v1/bodegas/{id}/desactivar", bodega), null)
                .andExpect(status().isConflict()).andReturn().getResponse().getContentAsString(
                        java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(error.contains("1 orden de compra abierta (OC-000007)"), error);
        assertTrue(datos(consultar("/api/v1/bodegas/{id}", bodega)).get("activo").asBoolean());
    }

    @org.springframework.beans.factory.annotation.Autowired
    private com.exodia.inventario.aplicacion.comando.BodegaService bodegas;

    @Test
    void unaBodegaDesactivadaSoloSeDevuelveAQuienLaPide() throws Exception {
        String codigoBodega = codigo("BX");
        long bodega = datos(enviar("/api/v1/bodegas", "{\"codigo\":\"%s\",\"nombre\":\"%s\"}"
                .formatted(codigoBodega, codigoBodega)).andExpect(status().isCreated())).path("id").asLong();
        pedir(delete("/api/v1/bodegas/{id}/desactivar", bodega), null).andExpect(status().isNoContent());

        consultar("/api/v1/bodegas/{id}", bodega).andExpect(status().isNotFound());
        org.junit.jupiter.api.Assertions.assertFalse(bodegas.obtenerAunDesactivada(empresaId, bodega).activo());
    }

    @Test
    void lasUbicacionesDeUnaBodegaDesactivadaSeLeenPeroNoSeOfrecen() throws Exception {
        String codigoBodega = codigo("BD");
        long bodega = datos(enviar("/api/v1/bodegas", "{\"codigo\":\"%s\",\"nombre\":\"%s\"}"
                .formatted(codigoBodega, codigoBodega)).andExpect(status().isCreated())).path("id").asLong();
        long ubicacion = datos(enviar("/api/v1/ubicaciones", "{\"bodegaId\":%d,\"codigo\":\"A\",\"nombre\":\"A\"}"
                .formatted(bodega)).andExpect(status().isCreated())).path("id").asLong();
        pedir(delete("/api/v1/bodegas/{id}/desactivar", bodega), null).andExpect(status().isNoContent());

        assertTrue(contiene(datos(consultar("/api/v1/ubicaciones?bodegaId={b}", bodega)), ubicacion));
        consultar("/api/v1/ubicaciones/{id}", ubicacion).andExpect(status().isOk());
        assertEquals(0, datos(consultar("/api/v1/ubicaciones/buscar?bodegaId={b}", bodega))
                .get("totalElementos").asInt());
        enviar("/api/v1/ubicaciones/vista-previa", "{\"bodegaId\":%d,\"codigo\":\"B\"}".formatted(bodega))
                .andExpect(status().isNotFound());

        Empresa ajena = empresaRepository.save(Empresa.builder().codigo(codigo("AJ")).nombre("Ajena").build());
        autenticarEmpresa(ajena.getId());
        try {
            consultar("/api/v1/ubicaciones?bodegaId={b}&incluirInactivas=true", bodega)
                    .andExpect(status().isNotFound());
            consultar("/api/v1/ubicaciones/{id}", ubicacion).andExpect(status().isNotFound());
        } finally {
            autenticarEmpresa(empresaId);
        }
    }

    private boolean porVencer(String consulta, String lote) throws Exception {
        JsonNode lotes = datos(consultar("/api/v1/lotes/por-vencer" + consulta).andExpect(status().isOk()));
        return StreamSupport.stream(lotes.spliterator(), false).anyMatch(l -> lote.equals(l.path("numeroLote").asText()));
    }

    private static boolean contiene(JsonNode lista, long id) {
        return StreamSupport.stream(lista.spliterator(), false).anyMatch(n -> n.path("id").asLong() == id);
    }
}
