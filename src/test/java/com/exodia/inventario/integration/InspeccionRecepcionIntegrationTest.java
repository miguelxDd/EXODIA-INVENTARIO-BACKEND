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

import com.exodia.inventario.infraestructura.integracion.ComprasAdapter;
import com.exodia.inventario.interfaz.dto.request.LiberarInspeccionRequest;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@Tag("integration")
@AutoConfigureMockMvc
class InspeccionRecepcionIntegrationTest extends BaseIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private EmpresaRepository empresaRepository;
    @Autowired private BodegaRepository bodegaRepository;
    @Autowired private UbicacionRepository ubicacionRepository;
    @Autowired private UnidadRepository unidadRepository;
    @Autowired private com.exodia.inventario.repository.recepcion.RecepcionRepository recepcionRepository;

    @Autowired private org.springframework.jdbc.core.JdbcTemplate jdbc;
    @Autowired private com.exodia.inventario.aplicacion.comando.LiberacionInspeccionService liberaciones;

    private Long empresaId;
    private Long bodegaId;
    private Long ubicacionId;
    private Long unidadId;

    @BeforeEach
    void setUp() {
        Empresa empresa = empresaRepository.findAll().stream()
                .filter(e -> "INS-TEST".equals(e.getCodigo()))
                .findFirst()
                .orElseGet(() -> empresaRepository.save(
                        Empresa.builder().codigo("INS-TEST").nombre("Empresa Inspeccion").build()));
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
    void loQueVaAInspeccionEntraEnCuarentenaYSoloSaleLoAceptado() throws Exception {
        var bodega = bodegaRepository.findById(bodegaId).orElseThrow();
        var cuarentena = ubicacionRepository.save(Ubicacion.builder().bodega(bodega).codigo("UB-CUA")
                .nombre("Cuarentena").tipoZona(com.exodia.inventario.domain.enums.TipoZona.CUARENTENA).build());
        var recibo = ubicacionRepository.save(Ubicacion.builder().bodega(bodega).codigo("UB-RCB").nombre("Recibo")
                .tipoZona(com.exodia.inventario.domain.enums.TipoZona.RECIBO).build());
        Mockito.when(comprasAdapter.consultarOrden(empresaId, 31L)).thenReturn(new ComprasAdapter.OrdenCompra(
                31L, 9L, "APROBADA", List.of(new ComprasAdapter.LineaOrden(100L, new BigDecimal("50")))));
        Mockito.when(comprasAdapter.productosEnInspeccion(empresaId, 31L)).thenReturn(java.util.Set.of(100L));
        String datos = """
                {"bodegaId":%d,"tipoRecepcion":"ORDEN_COMPRA","referenciaOrigenId":31,"lineas":[
                {"productoId":100,"unidadId":%d,"cantidad":20,"precioUnitario":2.50}]}
                """.formatted(bodegaId, unidadId);

        mockMvc.perform(post("/api/v1/recepciones").header("Idempotency-Key", "ins-" + java.util.UUID.randomUUID())
                        .header("Authorization", AUTORIZACION).contentType(MediaType.APPLICATION_JSON)
                        .content(datos.replace("\"cantidad\":20", "\"cantidad\":20,\"ubicacionId\":" + ubicacionId)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/v1/recepciones").header("Idempotency-Key", "ins-" + java.util.UUID.randomUUID())
                        .header("Authorization", AUTORIZACION).contentType(MediaType.APPLICATION_JSON).content(datos))
                .andExpect(status().isCreated());
        org.junit.jupiter.api.Assertions.assertEquals(List.of("CUARENTENA:UB-CUA:20"), existencias(cuarentena, recibo));

        var pedido = new LiberarInspeccionRequest(31L, "Aceptado", List.of(
                new LiberarInspeccionRequest.Linea(100L, new BigDecimal("15"))));
        String clave = "compras-insp-" + java.util.UUID.randomUUID();
        liberaciones.liberar(empresaId, clave, pedido);
        liberaciones.liberar(empresaId, clave, pedido);
        org.junit.jupiter.api.Assertions.assertEquals(List.of("CUARENTENA:UB-CUA:5", "DISPONIBLE:UB-RCB:15"),
                existencias(cuarentena, recibo));
    }

    @Test
    void sinZonaDeCuarentenaNoSeRecibeLoQueVaAInspeccion() throws Exception {
        var empresa = empresaRepository.findById(empresaId).orElseThrow();
        var bodega = bodegaRepository.save(Bodega.builder().empresa(empresa).codigo("BOD-SIN-CUA")
                .nombre("Sin cuarentena").build());
        var standby = ubicacionRepository.save(Ubicacion.builder().bodega(bodega).codigo("STANDBY").nombre("Standby")
                .tipoZona(com.exodia.inventario.domain.enums.TipoZona.RECIBO).build());
        Mockito.when(comprasAdapter.consultarOrden(empresaId, 32L)).thenReturn(new ComprasAdapter.OrdenCompra(
                32L, 9L, "APROBADA", List.of(new ComprasAdapter.LineaOrden(100L, new BigDecimal("50")))));
        Mockito.when(comprasAdapter.productosEnInspeccion(empresaId, 32L)).thenReturn(java.util.Set.of(100L));
        String datos = """
                {"bodegaId":%d,"tipoRecepcion":"ORDEN_COMPRA","referenciaOrigenId":32,"lineas":[
                {"productoId":100,"unidadId":%d,"cantidad":20,"precioUnitario":2.50}]}
                """.formatted(bodega.getId(), unidadId);

        for (String cuerpo : List.of(datos,
                datos.replace("\"cantidad\":20", "\"cantidad\":20,\"ubicacionId\":" + standby.getId()))) {
            mockMvc.perform(post("/api/v1/recepciones").header("Idempotency-Key", "ins-" + java.util.UUID.randomUUID())
                            .header("Authorization", AUTORIZACION).contentType(MediaType.APPLICATION_JSON)
                            .content(cuerpo))
                    .andExpect(status().isBadRequest());
        }
        org.junit.jupiter.api.Assertions.assertEquals(0, jdbc.queryForObject(
                "SELECT COUNT(*) FROM inv_contenedores WHERE bodega_id = ?", Integer.class, bodega.getId()));
        Mockito.verify(comprasAdapter, Mockito.never()).registrarRecepcion(Mockito.eq(empresaId), Mockito.eq(32L),
                Mockito.any(), Mockito.any(), Mockito.any(), Mockito.any());
    }

    private List<String> existencias(Ubicacion... ubicaciones) {
        return jdbc.queryForList("""
                SELECT e.codigo || ':' || u.codigo || ':' || CAST(SUM(o.cantidad) AS INTEGER)
                FROM inv_contenedores c JOIN inv_estados_contenedor e ON e.id = c.estado_id
                JOIN inv_ubicaciones u ON u.id = c.ubicacion_id JOIN inv_operaciones o ON o.contenedor_id = c.id
                WHERE c.ubicacion_id IN (?, ?) AND o.activo = true
                GROUP BY e.codigo, u.codigo ORDER BY 1
                """, String.class, ubicaciones[0].getId(), ubicaciones[1].getId());
    }
}
