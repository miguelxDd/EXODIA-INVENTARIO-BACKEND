package com.exodia.inventario.integration;

import com.exodia.inventario.domain.modelo.catalogo.*;
import com.exodia.inventario.repository.catalogo.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.exodia.inventario.infraestructura.integracion.ComprasAdapter;
import com.exodia.inventario.exception.RecepcionRechazadaException;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@Tag("integration")
@AutoConfigureMockMvc
class RecepcionIntegrationTest extends BaseIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private EmpresaRepository empresaRepository;
    @Autowired private BodegaRepository bodegaRepository;
    @Autowired private UbicacionRepository ubicacionRepository;
    @Autowired private UnidadRepository unidadRepository;
    @Autowired private com.exodia.inventario.repository.recepcion.RecepcionRepository recepcionRepository;

    @Autowired private org.springframework.jdbc.core.JdbcTemplate jdbc;
    @Autowired private com.exodia.inventario.aplicacion.comando.ComandoUnico comandos;

    private Long empresaId;
    private Long bodegaId;
    private Long ubicacionId;
    private Long unidadId;

    @BeforeEach
    void setUp() {
        Empresa empresa = empresaRepository.findAll().stream()
                .filter(e -> "REC-TEST".equals(e.getCodigo()))
                .findFirst()
                .orElseGet(() -> empresaRepository.save(
                        Empresa.builder().codigo("REC-TEST").nombre("Empresa Recepcion").build()));
        empresaId = empresa.getId();
        autenticarEmpresa(empresaId);

        Bodega bodega = bodegaRepository.findByEmpresaIdAndActivoTrue(empresaId).stream()
                .filter(b -> "BOD-REC".equals(b.getCodigo()))
                .findFirst()
                .orElseGet(() -> bodegaRepository.save(
                        Bodega.builder().empresa(empresa).codigo("BOD-REC").nombre("Bodega Recepcion").build()));
        bodegaId = bodega.getId();

        Ubicacion ubicacion = ubicacionRepository.findByBodegaIdAndActivoTrue(bodegaId).stream()
                .filter(u -> "UB-REC".equals(u.getCodigo()))
                .findFirst()
                .orElseGet(() -> ubicacionRepository.save(
                        Ubicacion.builder().bodega(bodega).codigo("UB-REC").nombre("Ubicacion Recepcion").build()));
        ubicacionId = ubicacion.getId();

        Unidad unidad = unidadRepository.findByEmpresaIdAndActivoTrue(empresaId).stream()
                .filter(u -> "UND-REC".equals(u.getCodigo()))
                .findFirst()
                .orElseGet(() -> unidadRepository.save(
                        Unidad.builder().empresa(empresa).codigo("UND-REC").nombre("Unidad").abreviatura("UR").build()));
        unidadId = unidad.getId();
    }

    @Test
    void unTipoDeRecepcionDesconocidoEsUnErrorDeDatos() throws Exception {
        mockMvc.perform(post("/api/v1/recepciones")
                        .header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                        .header("Authorization", AUTORIZACION).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"bodegaId":%d,"tipoRecepcion":"POR_AVION","lineas":[{"productoId":101,
                                "unidadId":%d,"ubicacionId":%d,"cantidad":1,"precioUnitario":1}]}
                                """.formatted(bodegaId, unidadId, ubicacionId)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void reintentarRecepcionConservaElResultadoYRechazaOtraCantidad() throws Exception {
        String clave = java.util.UUID.randomUUID().toString();
        String datos = """
                {"bodegaId":%d,"tipoRecepcion":"MANUAL","lineas":[{"productoId":101,
                "unidadId":%d,"ubicacionId":%d,"cantidad":25,"precioUnitario":10.00}]}
                """.formatted(bodegaId, unidadId, ubicacionId);
        String primero = null;
        for (int intento = 0; intento < 2; intento++) {
            var respuesta = mockMvc.perform(post("/api/v1/recepciones")
                            .header("Idempotency-Key", clave).header("Authorization", AUTORIZACION)
                            .contentType(MediaType.APPLICATION_JSON).content(datos))
                    .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
            var numero = new com.fasterxml.jackson.databind.ObjectMapper().readTree(respuesta)
                    .path("datos").path("numeroRecepcion").asText();
            org.junit.jupiter.api.Assertions.assertFalse(numero.isBlank());
            if (primero == null) primero = numero;
            org.junit.jupiter.api.Assertions.assertEquals(primero, numero);
        }
        mockMvc.perform(post("/api/v1/recepciones")
                        .header("Idempotency-Key", clave).header("Authorization", AUTORIZACION)
                        .contentType(MediaType.APPLICATION_JSON).content(datos.replace(":25,", ":26,")))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/v1/recepciones").header("Authorization", AUTORIZACION)
                        .contentType(MediaType.APPLICATION_JSON).content(datos)).andExpect(status().isBadRequest());
    }

    @Test
    void recepcionDeOrdenDeCompraRegistraEnComprasUnaVezYTomaElProveedorDeLaOrden() throws Exception {
        Mockito.when(comprasAdapter.consultarOrden(empresaId, 5L)).thenReturn(new ComprasAdapter.OrdenCompra(
                5L, 9L, "APROBADA", List.of(new ComprasAdapter.LineaOrden(100L, new BigDecimal("50")))));
        String clave = "oc-" + java.util.UUID.randomUUID();
        String datos = """
                {"bodegaId":%d,"tipoRecepcion":"ORDEN_COMPRA","referenciaOrigenId":5,"lineas":[
                {"productoId":100,"unidadId":%d,"ubicacionId":%d,"cantidad":20,"precioUnitario":2.50},
                {"productoId":100,"unidadId":%d,"ubicacionId":%d,"cantidad":5,"precioUnitario":2.50}]}
                """.formatted(bodegaId, unidadId, ubicacionId, unidadId, ubicacionId);
        String numero = null;
        for (int intento = 0; intento < 2; intento++) {
            var respuesta = mockMvc.perform(post("/api/v1/recepciones")
                            .header("Idempotency-Key", clave).header("Authorization", AUTORIZACION)
                            .contentType(MediaType.APPLICATION_JSON).content(datos))
                    .andExpect(status().isCreated()).andExpect(jsonPath("$.datos.proveedorId").value(9))
                    .andReturn().getResponse().getContentAsString();
            var actual = new com.fasterxml.jackson.databind.ObjectMapper().readTree(respuesta)
                    .path("datos").path("numeroRecepcion").asText();
            if (numero == null) numero = actual;
            org.junit.jupiter.api.Assertions.assertEquals(numero, actual);
        }
        Mockito.verify(comprasAdapter, Mockito.times(1)).registrarRecepcion(empresaId, 5L, clave, 9L, bodegaId,
                List.of(new ComprasAdapter.LineaRecepcionCompra(100L, new BigDecimal("25"))));
        Mockito.verify(comprasAdapter, Mockito.times(1)).confirmarRecepcion(empresaId, 5L, clave);
        mockMvc.perform(post("/api/v1/recepciones")
                        .header("Idempotency-Key", clave).header("Authorization", AUTORIZACION)
                        .contentType(MediaType.APPLICATION_JSON).content(datos.replace("\"cantidad\":20", "\"cantidad\":21")))
                .andExpect(status().isConflict());
        Mockito.verify(comprasAdapter, Mockito.times(1)).registrarRecepcion(Mockito.anyLong(), Mockito.anyLong(),
                Mockito.anyString(), Mockito.anyLong(), Mockito.any(), Mockito.anyList());
    }

    @Test
    void recepcionDeCompraPorCajaEntraEnUnidadBaseConSuCosto() throws Exception {
        Mockito.when(comprasAdapter.consultarOrden(empresaId, 7L)).thenReturn(new ComprasAdapter.OrdenCompra(
                7L, 9L, "APROBADA", List.of(new ComprasAdapter.LineaOrden(100L, new BigDecimal("48"),
                        BigDecimal.ONE, unidadId))));
        String clave = "caja-" + java.util.UUID.randomUUID();
        String datos = """
                {"bodegaId":%d,"tipoRecepcion":"ORDEN_COMPRA","referenciaOrigenId":7,"lineas":[
                {"productoId":100,"unidadId":%d,"ubicacionId":%d,"cantidad":48}]}
                """.formatted(bodegaId, unidadId, ubicacionId);
        mockMvc.perform(post("/api/v1/recepciones").header("Idempotency-Key", clave)
                        .header("Authorization", AUTORIZACION).contentType(MediaType.APPLICATION_JSON).content(datos))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.datos.lineas[0].unidadId").value(unidadId))
                .andExpect(jsonPath("$.datos.lineas[0].cantidad").value(48.0))
                .andExpect(jsonPath("$.datos.lineas[0].precioUnitario").value(1.0));
        Mockito.verify(comprasAdapter).registrarRecepcion(empresaId, 7L, clave, 9L, bodegaId,
                List.of(new ComprasAdapter.LineaRecepcionCompra(100L, new BigDecimal("48"))));
    }

    @Test
    void elCostoDeUnaOrdenEsElImporteDeComprasAunqueLaLineaTraigaOtroPrecio() throws Exception {
        // 3 cajas de 24 a 10: el unitario 0.416667 por 72 daría 30.000024
        Mockito.when(comprasAdapter.consultarOrden(empresaId, 8L)).thenReturn(new ComprasAdapter.OrdenCompra(
                8L, 9L, "APROBADA", List.of(new ComprasAdapter.LineaOrden(100L, new BigDecimal("72"),
                        new BigDecimal("0.416667"), unidadId))));
        String clave = "costo-" + java.util.UUID.randomUUID();
        Mockito.when(comprasAdapter.registrarRecepcion(Mockito.eq(empresaId), Mockito.eq(8L), Mockito.eq(clave),
                Mockito.any(), Mockito.any(), Mockito.any())).thenReturn(java.util.Map.of(100L, new BigDecimal("30.00")));
        String datos = """
                {"bodegaId":%d,"tipoRecepcion":"ORDEN_COMPRA","referenciaOrigenId":8,"lineas":[
                {"productoId":100,"unidadId":%d,"ubicacionId":%d,"cantidad":24,"precioUnitario":99},
                {"productoId":100,"unidadId":%d,"ubicacionId":%d,"cantidad":48,"cantidadMerma":6}]}
                """.formatted(bodegaId, unidadId, ubicacionId, unidadId, ubicacionId);
        var respuesta = mockMvc.perform(post("/api/v1/recepciones").header("Idempotency-Key", clave)
                        .header("Authorization", AUTORIZACION).contentType(MediaType.APPLICATION_JSON).content(datos))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.datos.lineas[0].precioUnitario").value(0.416667))
                .andReturn().getResponse().getContentAsString();
        long id = new com.fasterxml.jackson.databind.ObjectMapper().readTree(respuesta).path("datos").path("id").asLong();
        var importes = jdbc.queryForList("""
                SELECT c.importe FROM inv_costos_operacion c JOIN inv_operaciones o ON o.id = c.operacion_id
                WHERE o.tipo_referencia = 'RECEPCION' AND o.referencia_id = ? ORDER BY o.id
                """, BigDecimal.class, id);
        org.junit.jupiter.api.Assertions.assertEquals(2, importes.size());
        org.junit.jupiter.api.Assertions.assertEquals(0, new BigDecimal("10.00").compareTo(importes.get(0)));
        org.junit.jupiter.api.Assertions.assertEquals(0, new BigDecimal("20.00").compareTo(importes.get(1)));
        mockMvc.perform(post("/api/v1/recepciones").header("Authorization", AUTORIZACION)
                        .contentType(MediaType.APPLICATION_JSON).content(datos)).andExpect(status().isBadRequest());
    }

    @Test
    void resolverConfirmaLaRecepcionHechaYDescartaLaQueNuncaLlego() throws Exception {
        String hecha = "res-" + java.util.UUID.randomUUID();
        String datos = """
                {"bodegaId":%d,"tipoRecepcion":"MANUAL","lineas":[{"productoId":101,
                "unidadId":%d,"ubicacionId":%d,"cantidad":1,"precioUnitario":1}]}
                """.formatted(bodegaId, unidadId, ubicacionId);
        mockMvc.perform(post("/api/v1/recepciones").header("Idempotency-Key", hecha)
                        .header("Authorization", AUTORIZACION).contentType(MediaType.APPLICATION_JSON).content(datos))
                .andExpect(status().isCreated());
        org.junit.jupiter.api.Assertions.assertFalse(comandos.descartar(empresaId, "RECEPCION", hecha));

        String perdida = "res-" + java.util.UUID.randomUUID();
        org.junit.jupiter.api.Assertions.assertTrue(comandos.descartar(empresaId, "RECEPCION", perdida));
        org.junit.jupiter.api.Assertions.assertTrue(comandos.descartar(empresaId, "RECEPCION", perdida));
        long antes = recepcionRepository.count();
        mockMvc.perform(post("/api/v1/recepciones").header("Idempotency-Key", perdida)
                        .header("Authorization", AUTORIZACION).contentType(MediaType.APPLICATION_JSON).content(datos))
                .andExpect(status().isConflict());
        org.junit.jupiter.api.Assertions.assertEquals(antes, recepcionRepository.count());
    }

    @Test
    void recepcionDeOrdenDeCompraRechazadaPorComprasNoDejaStockNiRecepcion() throws Exception {
        Mockito.when(comprasAdapter.consultarOrden(empresaId, 6L)).thenReturn(new ComprasAdapter.OrdenCompra(
                6L, 9L, "APROBADA", List.of(new ComprasAdapter.LineaOrden(100L, new BigDecimal("50")))));
        Mockito.doThrow(new RecepcionRechazadaException("saldo")).when(comprasAdapter)
                .registrarRecepcion(Mockito.eq(empresaId), Mockito.eq(6L), Mockito.anyString(), Mockito.any(), Mockito.any(), Mockito.any());
        long antes = recepcionRepository.count();
        String datos = """
                {"bodegaId":%d,"tipoRecepcion":"ORDEN_COMPRA","referenciaOrigenId":6,"proveedorId":9,"lineas":[
                {"productoId":100,"unidadId":%d,"ubicacionId":%d,"cantidad":99}]}
                """.formatted(bodegaId, unidadId, ubicacionId);
        mockMvc.perform(post("/api/v1/recepciones").header("Idempotency-Key", "oc-rechazo-" + java.util.UUID.randomUUID())
                        .header("Authorization", AUTORIZACION).contentType(MediaType.APPLICATION_JSON).content(datos))
                .andExpect(status().isConflict());
        org.junit.jupiter.api.Assertions.assertEquals(antes, recepcionRepository.count());
        mockMvc.perform(post("/api/v1/recepciones").header("Idempotency-Key", "oc-ajeno-" + java.util.UUID.randomUUID())
                        .header("Authorization", AUTORIZACION).contentType(MediaType.APPLICATION_JSON)
                        .content(datos.replace("\"proveedorId\":9", "\"proveedorId\":8")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deberiaCrearRecepcionCompleta() throws Exception {
        String recepcionJson = String.format("""
                {
                    "bodegaId": %d,
                    "tipoRecepcion": "MANUAL",
                    "lineas": [{
                        "productoId": 100,
                        "unidadId": %d,
                        "ubicacionId": %d,
                        "cantidad": 25,
                        "precioUnitario": 10.00
                    }]
                }
                """, bodegaId, unidadId, ubicacionId);

        mockMvc.perform(post("/api/v1/recepciones")
                .header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                        .header("Authorization", AUTORIZACION)
                        .header("X-Empresa-Id", empresaId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(recepcionJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.exito").value(true))
                .andExpect(jsonPath("$.datos.numeroRecepcion").isNotEmpty())
                .andExpect(jsonPath("$.datos.estado").value("CONFIRMADO"));
    }

    @Test
    void deberiaCrearRecepcionYConsultarStock() throws Exception {
        String recepcionJson = String.format("""
                {
                    "bodegaId": %d,
                    "tipoRecepcion": "MANUAL",
                    "lineas": [{
                        "productoId": 101,
                        "unidadId": %d,
                        "ubicacionId": %d,
                        "cantidad": 50,
                        "precioUnitario": 5.00
                    }]
                }
                """, bodegaId, unidadId, ubicacionId);

        mockMvc.perform(post("/api/v1/recepciones")
                .header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                        .header("Authorization", AUTORIZACION)
                        .header("X-Empresa-Id", empresaId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(recepcionJson))
                .andExpect(status().isCreated());

        // Consultar stock consolidado
        mockMvc.perform(get("/api/v1/inventario/stock/consolidado")
                        .header("Authorization", AUTORIZACION)
                        .header("X-Empresa-Id", empresaId)
                        .param("pagina", "0")
                        .param("tamanio", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exito").value(true));

        // Consultar stock por producto y bodega
        mockMvc.perform(get("/api/v1/inventario/stock/producto-bodega")
                        .header("Authorization", AUTORIZACION)
                        .header("X-Empresa-Id", empresaId)
                        .param("productoId", "101")
                        .param("bodegaId", bodegaId.toString()))
                .andExpect(status().isOk());
    }

    @Test
    void deberiaCrearRecepcionYConsultarKardex() throws Exception {
        String recepcionJson = String.format("""
                {
                    "bodegaId": %d,
                    "tipoRecepcion": "MANUAL",
                    "lineas": [{
                        "productoId": 102,
                        "unidadId": %d,
                        "ubicacionId": %d,
                        "cantidad": 10,
                        "precioUnitario": 20.00
                    }]
                }
                """, bodegaId, unidadId, ubicacionId);

        mockMvc.perform(post("/api/v1/recepciones")
                .header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                        .header("Authorization", AUTORIZACION)
                        .header("X-Empresa-Id", empresaId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(recepcionJson))
                .andExpect(status().isCreated());

        // Consultar kardex
        mockMvc.perform(get("/api/v1/inventario/kardex")
                        .header("Authorization", AUTORIZACION)
                        .header("X-Empresa-Id", empresaId)
                        .param("pagina", "0")
                        .param("tamanio", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exito").value(true));
    }

    @Test
    void deberiaFallarConBodegaInexistente() throws Exception {
        String recepcionJson = String.format("""
                {
                    "bodegaId": 999999,
                    "tipoRecepcion": "MANUAL",
                    "lineas": [{
                        "productoId": 100,
                        "unidadId": %d,
                        "ubicacionId": %d,
                        "cantidad": 10,
                        "precioUnitario": 5.00
                    }]
                }
                """, unidadId, ubicacionId);

        mockMvc.perform(post("/api/v1/recepciones")
                .header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                        .header("Authorization", AUTORIZACION)
                        .header("X-Empresa-Id", empresaId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(recepcionJson))
                .andExpect(status().isNotFound());
    }

    @Test
    void deberiaListarContenedoresProximosAVencerSegunConfiguracionEmpresa() throws Exception {
        mockMvc.perform(patch("/api/v1/configuracion-empresa")
                        .header("Authorization", AUTORIZACION)
                        .header("X-Empresa-Id", empresaId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "diasAlertaVencimiento": 7
                                }
                                """))
                .andExpect(status().isOk());

        LocalDate fechaCercana = LocalDate.now().plusDays(5);
        LocalDate fechaLejana = LocalDate.now().plusDays(20);

        recepcionarConVencimiento(150, 10, 12.00, "LOT-CERCA", fechaCercana);
        recepcionarConVencimiento(151, 10, 14.00, "LOT-LEJOS", fechaLejana);

        mockMvc.perform(get("/api/v1/inventario/stock/proximos-a-vencer")
                        .header("Authorization", AUTORIZACION)
                        .header("X-Empresa-Id", empresaId)
                        .param("bodegaId", bodegaId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos[?(@.numeroLote=='LOT-CERCA')]", hasSize(1)))
                .andExpect(jsonPath("$.datos[?(@.numeroLote=='LOT-LEJOS')]", hasSize(0)));
    }

    private MvcResult recepcionarConVencimiento(int productoId,
                                                int cantidad,
                                                double precioUnitario,
                                                String numeroLote,
                                                LocalDate fechaVencimiento) throws Exception {
        String recepcionJson = String.format("""
                {
                    "bodegaId": %d,
                    "tipoRecepcion": "MANUAL",
                    "lineas": [{
                        "productoId": %d,
                        "unidadId": %d,
                        "ubicacionId": %d,
                        "cantidad": %d,
                        "precioUnitario": %.2f,
                        "numeroLote": "%s",
                        "fechaVencimiento": "%s"
                    }]
                }
                """, bodegaId, productoId, unidadId, ubicacionId, cantidad,
                precioUnitario, numeroLote, fechaVencimiento);

        return mockMvc.perform(post("/api/v1/recepciones")
                .header("Idempotency-Key", java.util.UUID.randomUUID().toString())
                        .header("Authorization", AUTORIZACION)
                        .header("X-Empresa-Id", empresaId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(recepcionJson))
                .andExpect(status().isCreated())
                .andReturn();
    }
}
