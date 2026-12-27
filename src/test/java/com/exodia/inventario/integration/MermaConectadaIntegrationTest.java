package com.exodia.inventario.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.util.concurrent.ThreadLocalRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Tag("integration")
class MermaConectadaIntegrationTest extends AlmacenIntegrationBase {

    @Autowired
    private JdbcTemplate jdbc;

    private long producto;
    private long merma;
    private long contenedor;

    @BeforeEach
    void preparar() throws Exception {
        prepararEscenario("MER");
        producto = ThreadLocalRandom.current().nextLong(1_000_000, 9_000_000);
        jdbc.update("DELETE FROM inv_config_almacen_tipos WHERE config_id IN (SELECT id FROM inv_config_almacen WHERE empresa_id = ?)", empresaId);
        jdbc.update("DELETE FROM inv_config_almacen WHERE empresa_id = ?", empresaId);
        jdbc.update("UPDATE inv_config_merma SET activo = false WHERE empresa_id = ?", empresaId);
        merma = zona("MERMA");
        contenedor = contenedorEn(ubicacionId, producto, 10);
    }

    private BigDecimal existencia(long id) {
        return jdbc.queryForObject("SELECT COALESCE(SUM(cantidad), 0) FROM inv_operaciones WHERE activo AND contenedor_id = ?",
                BigDecimal.class, id);
    }

    private boolean apartado(long id) throws Exception {
        for (JsonNode n : datos(consultar("/api/v1/mermas/apartados?bodegaId={b}", bodegaId))) {
            if (n.path("contenedorId").asLong() == id) return true;
        }
        return false;
    }

    private String apartar(long id, int cantidad) {
        return "{\"contenedorId\":%d,\"cantidad\":%d,\"ubicacionId\":%d,\"motivoCodigo\":\"ROTURA\"}"
                .formatted(id, cantidad, merma);
    }

    private String baja(long id, int cantidad) {
        return "{\"contenedorId\":%d,\"cantidadMerma\":%d}".formatted(id, cantidad);
    }

    private void exigirApartado() throws Exception {
        long version = datos(consultar("/api/v1/config-almacen")).path("version").asLong();
        reemplazar("/api/v1/config-almacen", "{\"version\":%d,\"mermaExigeApartar\":true}".formatted(version))
                .andExpect(status().isOk());
    }

    @Test
    void apartarSeparaEnLaZonaDeMermaYLaRepeticionNoDuplica() throws Exception {
        String clave = codigo("K");
        String cuerpo = apartar(contenedor, 4);
        JsonNode primero = datos(pedir(post("/api/v1/mermas/apartar").header("Idempotency-Key", clave), cuerpo)
                .andExpect(status().isCreated()));
        JsonNode segundo = datos(pedir(post("/api/v1/mermas/apartar").header("Idempotency-Key", clave), cuerpo)
                .andExpect(status().isCreated()));

        assertEquals(primero.path("contenedorId").asLong(), segundo.path("contenedorId").asLong());
        assertEquals(merma, primero.path("ubicacionId").asLong());
        assertEquals(6, existencia(contenedor).intValue());
        assertEquals(4, existencia(primero.path("contenedorId").asLong()).intValue());
        assertEquals(true, apartado(primero.path("contenedorId").asLong()));

        enviar("/api/v1/mermas", baja(primero.path("contenedorId").asLong(), 4)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.datos.motivoCodigo").value("ROTURA"))
                .andExpect(jsonPath("$.datos.ubicacionId").value(merma));
        assertEquals(false, apartado(primero.path("contenedorId").asLong()));
    }

    @Test
    void siLaEmpresaExigeApartarNoHayBajaDirecta() throws Exception {
        exigirApartado();
        enviar("/api/v1/mermas", baja(contenedor, 1)).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigoError").value("INV-046"));
        enviar("/api/v1/mermas/por-producto", "{\"productoId\":%d,\"bodegaId\":%d,\"unidadId\":%d,\"cantidad\":1}"
                .formatted(producto, bodegaId, unidadId)).andExpect(status().isUnprocessableEntity());

        long apartado = datos(enviar("/api/v1/mermas/apartar", apartar(contenedor, 3)).andExpect(status().isCreated()))
                .path("contenedorId").asLong();
        enviar("/api/v1/mermas/por-producto", "{\"productoId\":%d,\"bodegaId\":%d,\"unidadId\":%d,\"cantidad\":2}"
                .formatted(producto, bodegaId, unidadId)).andExpect(status().isCreated());
        assertEquals(1, existencia(apartado).intValue());
        assertEquals(7, existencia(contenedor).intValue());
    }

    @Test
    void losPorcentajesDeLaEmpresaYDelProductoLimitanYSeEvaluanPorCodigo() throws Exception {
        enviar("/api/v1/config-merma", "{\"tipoMerma\":\"MANUAL\",\"porcentajeMerma\":50}")
                .andExpect(status().isCreated());
        long propia = datos(enviar("/api/v1/config-merma",
                "{\"productoId\":%d,\"tipoMerma\":\"MANUAL\",\"porcentajeMerma\":10}".formatted(producto))
                .andExpect(status().isCreated())).path("id").asLong();
        String codigo = jdbc.queryForObject("SELECT codigo_barras FROM inv_contenedores WHERE id = ?", String.class,
                contenedor);

        JsonNode evaluacion = datos(consultar("/api/v1/mermas/evaluacion?codigoBarras={c}", codigo)
                .andExpect(status().isOk()));
        assertEquals(1, evaluacion.path("cantidadMaxima").asDouble());
        assertEquals(merma > 0, evaluacion.path("ubicacionMermaId").asLong() > 0);
        enviar("/api/v1/mermas/apartar", apartar(contenedor, 2)).andExpect(status().isBadRequest());
        enviar("/api/v1/mermas", "{\"codigoBarras\":\"%s\",\"cantidadMerma\":1}".formatted(codigo))
                .andExpect(status().isCreated());

        parchar("/api/v1/config-merma/{id}", "{\"limpiar\":[\"porcentajeMerma\"]}", propia).andExpect(status().isOk());
        enviar("/api/v1/mermas", baja(contenedor, 5)).andExpect(status().isCreated());
    }

    @Test
    void conFrecuenciaConfiguradaVariasMermasPreviasNoRompen() throws Exception {
        enviar("/api/v1/mermas", baja(contenedor, 1)).andExpect(status().isCreated());
        enviar("/api/v1/mermas", baja(contenedor, 1)).andExpect(status().isCreated());
        enviar("/api/v1/config-merma", "{\"productoId\":%d,\"tipoMerma\":\"MANUAL\",\"frecuenciaDias\":7}"
                .formatted(producto)).andExpect(status().isCreated());

        enviar("/api/v1/mermas", baja(contenedor, 1)).andExpect(status().isBadRequest());
    }

    @Test
    void soloSeApartaEnZonaDeMermaYLoApartadoNoSeVende() throws Exception {
        enviar("/api/v1/mermas/apartar",
                "{\"contenedorId\":%d,\"cantidad\":1,\"ubicacionId\":%d,\"motivoCodigo\":\"ROTURA\"}"
                        .formatted(contenedor, ubicacionId)).andExpect(status().isBadRequest());
        enviar("/api/v1/mermas/apartar", apartar(contenedor, 10)).andExpect(status().isCreated());

        assertEquals(0, datos(consultar("/api/v1/inventario/stock/disponible-fefo?productoId={p}&bodegaId={b}",
                producto, bodegaId)).size());
    }
}
