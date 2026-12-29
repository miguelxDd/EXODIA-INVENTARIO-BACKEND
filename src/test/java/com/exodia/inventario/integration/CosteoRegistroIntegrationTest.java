package com.exodia.inventario.integration;

import com.exodia.inventario.aplicacion.comando.costeo.RelojInventario;
import com.exodia.inventario.domain.enums.TipoOperacionConversion;
import com.exodia.inventario.domain.modelo.catalogo.*;
import com.exodia.inventario.infraestructura.integracion.TerceroAdapter;
import com.exodia.inventario.repository.catalogo.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

@Tag("integration")
@AutoConfigureMockMvc
class CosteoRegistroIntegrationTest extends BaseIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper json;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private EmpresaRepository empresas;
    @Autowired private BodegaRepository bodegas;
    @Autowired private UbicacionRepository ubicaciones;
    @Autowired private UnidadRepository unidades;
    @Autowired private ConversionUnidadRepository conversiones;
    @MockitoSpyBean private RelojInventario reloj;

    private long empresa;
    private long bodega;
    private long bodega2;
    private long ubicacion;
    private long ubicacion2;
    private long ubicacionB;
    private long unidad;

    @BeforeEach
    void setUp() {
        String codigo = "C" + UUID.randomUUID().toString().substring(0, 8);
        Empresa e = empresas.save(Empresa.builder().codigo(codigo).nombre("Costeo " + codigo).build());
        empresa = e.getId();
        autenticarAdministrador(empresa);
        Bodega b1 = bodegas.save(Bodega.builder().empresa(e).codigo("B1-" + codigo).nombre("Uno").build());
        Bodega b2 = bodegas.save(Bodega.builder().empresa(e).codigo("B2-" + codigo).nombre("Dos").build());
        bodega = b1.getId();
        bodega2 = b2.getId();
        ubicacion = ubicaciones.save(Ubicacion.builder().bodega(b1).codigo("U1").nombre("U1").build()).getId();
        ubicacion2 = ubicaciones.save(Ubicacion.builder().bodega(b1).codigo("U2").nombre("U2").build()).getId();
        ubicacionB = ubicaciones.save(Ubicacion.builder().bodega(b2).codigo("U1").nombre("U1").build()).getId();
        unidad = unidades.save(Unidad.builder().empresa(e).codigo("UND").nombre("Unidad").abreviatura("U").build()).getId();
        Mockito.when(terceroAdapter.describir(Mockito.eq(empresa), Mockito.anyLong()))
                .thenAnswer(i -> Optional.of(new TerceroAdapter.Tercero("Tercero " + i.getArgument(1), "SV")));
    }

    @Test
    void promedioPonderadoConSalidaDevolucionMovimientoYAjusteDePrecio() throws Exception {
        recibir(501, "10", "2");
        long contenedor = recibir(501, "10", "4").at("/lineas/0/contenedorId").asLong();
        assertCorte(501, null, "20", "3");

        vender(7001, 501, "5");
        assertCorte(501, null, "15", "3");

        mover(contenedor, ubicacion2);
        assertCorte(501, null, "15", "3");

        recibir(501, "5", "7");
        assertCorte(501, null, "20", "4");

        // La devolución vuelve al costo de aquella salida (3), no al promedio vigente (4).
        devolver(7001, 501, "2").andExpect(201);
        assertCorte(501, null, "22", "3.9090909091");
        devolver(7001, 501, "4").andExpect(400);

        ajustarPrecio(contenedor, "5");
        var filas = registro(501, null);
        var revaluacion = filas.get(filas.size() - 1);
        assertEquals("AJUSTE_INFORMATIVO", revaluacion.get("tipoOperacion").asText());
        double stock = jdbc.queryForObject("SELECT SUM(cantidad) FROM inv_operaciones WHERE contenedor_id = ?",
                Double.class, contenedor);
        assertEquals(stock, revaluacion.get("entradaMonto").asDouble(), 0.000001);

        assertEquals("SALDO_ANTERIOR", filas.getFirst().get("tipoOperacion").asText());
        assertTrue(filas.stream().noneMatch(f -> f.get("tipoOperacion").asText().contains("MOVIMIENTO")));
        assertCuadre(filas);
        assertEquals(correlativos(), java.util.stream.LongStream.rangeClosed(1, correlativos().size()).boxed().toList());
        assertTrue(filas.stream().filter(f -> f.get("tipoOperacion").asText().equals("RECEPCION"))
                .anyMatch(f -> "DEVOLUCION".equals(f.get("origenCosto").asText())));
        var fisico = obtener("/api/v1/fuentes-reporte/inventario-fisico?fechaCorte=" + reloj.hoy()).at("/contenido/0");
        assertEquals("KARDEX", fisico.get("origen").asText());
        assertEquals(filas.getLast().get("saldoUnidades").decimalValue(), fisico.get("cantidad").decimalValue());
        assertEquals(filas.getLast().get("saldoMonto").asDouble(), fisico.get("costoTotal").asDouble(), 0.01);

        var kardex = obtener("/api/v1/inventario/kardex?productoId=501").at("/contenido");
        kardex.forEach(o -> assertTrue(o.hasNonNull("costoUnitario"), o.toString()));
    }

    @Autowired private com.exodia.inventario.aplicacion.comando.AjusteCostoService ajustesDeCosto;

    @Test
    void laDiferenciaDeLaFacturaSoloRevalorizaLoQueSigueEnExistencia() throws Exception {
        recibir(601, "10", "2");
        vender(7601, 601, "4");

        var subida = ajusteDeCosto("fp-1", null, 601, "10", "3.00");
        assertEquals(new BigDecimal("1.80"), subida.capitalizado());
        assertEquals(new BigDecimal("1.20"), subida.variacion());
        assertCorte(601, null, "6", "2.3");
        assertEquals(subida, ajusteDeCosto("fp-1", null, 601, "10", "3.00"));
        assertCorte(601, null, "6", "2.3");

        var deshecho = ajusteDeCosto("fp-1-r", "fp-1", 601, "10", "0");
        assertEquals(new BigDecimal("-1.80"), deshecho.capitalizado());
        assertEquals(new BigDecimal("-1.20"), deshecho.variacion());
        assertCorte(601, null, "6", "2");

        var rebaja = ajusteDeCosto("fp-2", null, 601, "10", "-30.00");
        assertEquals(new BigDecimal("-12.00"), rebaja.capitalizado());
        assertEquals(new BigDecimal("-18.00"), rebaja.variacion());

        vender(7602, 601, "6");
        var sinExistencia = ajusteDeCosto("fp-3", null, 601, "10", "5.00");
        assertEquals(new BigDecimal("0.00"), sinExistencia.capitalizado());
        assertEquals(new BigDecimal("5.00"), sinExistencia.variacion());

        var origen = jdbc.queryForList("SELECT c.origen_costo FROM inv_costos_operacion c WHERE c.empresa_id = ? "
                + "AND c.producto_id = 601 AND c.origen_costo = 'AJUSTE_COSTO_COMPRA'", String.class, empresa);
        assertEquals(3, origen.size());
        assertEquals(3, jdbc.queryForObject("SELECT COUNT(*) FROM inv_v_registro WHERE empresa_id = ? "
                + "AND producto_id = 601 AND numero_documento = 'DTE-03-PRUEBA'", Integer.class, empresa));
    }

    private com.exodia.inventario.interfaz.dto.response.AjusteCostoResponse.Linea ajusteDeCosto(
            String clave, String revierte, long producto, String cantidad, String diferencia) {
        var pedido = new com.exodia.inventario.interfaz.dto.request.CrearAjusteCostoRequest(1L,
                new com.exodia.inventario.interfaz.dto.request.DocumentoRequest("03", "DTE-03-PRUEBA",
                        LocalDate.now()), 9L, "Proveedor de prueba", revierte,
                List.of(new com.exodia.inventario.interfaz.dto.request.CrearAjusteCostoRequest.Linea(producto,
                        unidad, new BigDecimal(cantidad), new BigDecimal(diferencia))));
        return ajustesDeCosto.registrar(empresa, clave, pedido).lineas().getFirst();
    }

    @Autowired private com.exodia.inventario.aplicacion.comando.DevolucionProveedorService devoluciones;

    @Test
    void laDevolucionAlProveedorSaleAlPromedioYSeReintegraAlMismoImporte() throws Exception {
        long contenedor = recibir(701, "10", "3").at("/lineas/0/contenedorId").asLong();
        var lineas = List.of(new com.exodia.inventario.infraestructura.integracion.ComprasAdapter.LineaDevolucion(
                701L, unidad, new BigDecimal("4")));
        var pendiente = new com.exodia.inventario.infraestructura.integracion.ComprasAdapter.Devolucion(
                41L, "DP-000001", "OC-000001", 9L, bodega, "Dañado", "APROBADA", lineas);
        Mockito.when(comprasAdapter.devolucion(empresa, 41L)).thenReturn(pendiente);

        var detalle = devoluciones.obtener(empresa, 41L);
        assertEquals(1, detalle.contenedores().size());

        var incompleto = new com.exodia.inventario.interfaz.dto.request.DespachoDevolucionRequest(List.of(
                new com.exodia.inventario.interfaz.dto.request.DespachoDevolucionRequest.Linea(
                        contenedor, new BigDecimal("3"))));
        org.junit.jupiter.api.Assertions.assertThrows(
                com.exodia.inventario.exception.OperacionInvalidaException.class,
                () -> devoluciones.despachar(empresa, 41L, "dev-0", incompleto));
        assertCorte(701, null, "10", "3");

        var salida = devoluciones.despachar(empresa, 41L, "dev-1",
                new com.exodia.inventario.interfaz.dto.request.DespachoDevolucionRequest(List.of(
                        new com.exodia.inventario.interfaz.dto.request.DespachoDevolucionRequest.Linea(
                                contenedor, new BigDecimal("4")))));
        assertEquals(new BigDecimal("12.00"), salida.costo());
        assertCorte(701, null, "6", "3");
        Mockito.verify(comprasAdapter).despacharDevolucion(empresa, 41L, "dev-1",
                java.util.Map.of(701L, new BigDecimal("12.00")));

        assertEquals(new BigDecimal("12.00"), devoluciones.reintegrar(empresa, 41L).costo());
        assertEquals(new BigDecimal("12.00"), devoluciones.reintegrar(empresa, 41L).costo());
        assertCorte(701, null, "10", "3");
        assertCuadre(registro(701, null));
    }

    @Test
    void devolucionEnOtraUnidadSeConvierteALaUnidadBase() throws Exception {
        Empresa e = empresas.findById(empresa).orElseThrow();
        long docena = unidades.save(Unidad.builder().empresa(e).codigo("DOC").nombre("Docena").abreviatura("DOC")
                .build()).getId();
        conversiones.save(ConversionUnidad.builder().empresa(e).unidadOrigen(unidades.findById(docena).orElseThrow())
                .unidadDestino(unidades.findById(unidad).orElseThrow()).factorConversion(new BigDecimal("12"))
                .tipoOperacion(TipoOperacionConversion.MULTIPLICAR).build());
        recibir(551, "24", "2");
        vender(7101, 551, "12");

        devolverEn(7101, 551, docena, "1", "99").andExpect(201);
        assertCorte(551, null, "24", "2");
        devolverEn(7101, 551, docena, "1", "99").andExpect(400);
    }

    @Test
    void trasladoNoCambiaElCostoYLaVistaPorBodegaCuadra() throws Exception {
        recibir(601, "10", "6");
        var transferencia = json.readTree(enviar(post("/api/v1/transferencias"), """
                {"bodegaOrigenId":%d,"bodegaDestinoId":%d,"tipoTransferencia":"POR_PRODUCTO",
                 "lineas":[{"productoId":601,"unidadId":%d,"cantidadSolicitada":4}]}
                """.formatted(bodega, bodega2, unidad))).at("/datos/id").asLong();
        enviar(patch("/api/v1/transferencias/{id}/confirmar", transferencia), null);
        var despacho = json.readTree(enviar(patch("/api/v1/transferencias/{id}/despachar", transferencia), null));
        var corte = obtener("/api/v1/existencias/corte?fecha=" + reloj.hoy() + "&productoId=601").at("/contenido/0");
        assertEquals(10, corte.get("cantidad").asDouble(), 0);
        assertEquals(4, corte.get("enTransito").asDouble(), 0);
        long contenedor = despacho.at("/datos/contenedores/0/contenedorId").asLong();
        enviar(patch("/api/v1/transferencias/{id}/recibir", transferencia), """
                {"ubicacionDestinoId":%d,"contenedores":[{"contenedorId":%d}]}""".formatted(ubicacionB, contenedor));

        assertCorte(601, null, "10", "6");
        assertCorte(601, bodega2, "4", "6");
        assertEquals(1, registro(601, null).stream().filter(f -> f.hasNonNull("operacionId")).count());
        var destino = registro(601, bodega2);
        assertCuadre(destino);
        assertEquals(24, destino.getLast().get("saldoMonto").asDouble(), 0.000001);
    }

    @Test
    void recepcionesConcurrentesAcumulanSinHuecosNiInterbloqueos() throws Exception {
        try (var hilos = Executors.newFixedThreadPool(6)) {
            var tareas = new ArrayList<java.util.concurrent.Callable<JsonNode>>();
            for (int i = 0; i < 12; i++) {
                int par = i % 2;
                String lineas = linea(701 + par, "5", "2") + "," + linea(702 - par, "5", "4");
                tareas.add(() -> recibirLineas(lineas));
            }
            for (var futuro : hilos.invokeAll(tareas)) futuro.get();
        }
        assertCorte(701, null, "60", "3");
        assertCorte(702, null, "60", "3");
        assertEquals(java.util.stream.LongStream.rangeClosed(1, 24).boxed().toList(), correlativos());
        assertCuadre(registro(701, null));
    }

    @Test
    void unaRecepcionFallidaNoDejaHuecoYElDocumentoSeAdjuntaUnaVez() throws Exception {
        String conDocumento = """
                {"bodegaId":%d,"tipoRecepcion":"MANUAL","proveedorId":44,
                 "documento":{"tipo":"03","numero":"DTE-03-1","fecha":"2026-01-15"},"lineas":[%s]}
                """.formatted(bodega, linea(801, "10", "2"));
        enviar(post("/api/v1/recepciones"), conDocumento);
        rechazar(post("/api/v1/recepciones"), """
                {"bodegaId":%d,"tipoRecepcion":"MANUAL","lineas":[%s,{"productoId":801,"unidadId":%d,
                 "ubicacionId":999999,"cantidad":1}]}""".formatted(bodega, linea(801, "1", "2"), unidad), 404);
        vender(8001, 801, "3");
        assertEquals(List.of(1L, 2L), correlativos());

        String adjunto = """
                {"tipoReferencia":"VENTA","referenciaId":8001,"terceroId":55,
                 "documento":{"tipo":"01","numero":"DTE-01-9","fecha":"2026-02-01"}}""";
        enviar(post("/api/v1/registro-control/documentos"), adjunto);
        enviar(post("/api/v1/registro-control/documentos"), adjunto);
        rechazar(post("/api/v1/registro-control/documentos"), adjunto.replace("DTE-01-9", "OTRO"), 409);

        var filas = registro(801, null);
        var compra = filas.get(1);
        assertEquals("03", compra.get("tipoDocumento").asText());
        assertEquals("DTE-03-1", compra.get("numeroDocumento").asText());
        assertEquals("Tercero 44", compra.get("terceroNombre").asText());
        assertEquals("SV", compra.get("terceroPais").asText());
        assertEquals("COMPRA_LOCAL", compra.get("origenCosto").asText());
        var venta = filas.get(2);
        assertEquals("DTE-01-9", venta.get("numeroDocumento").asText());
        assertEquals("Tercero 55", venta.get("terceroNombre").asText());

        String propia = empresaCodigo();
        ajena();
        assertTrue(registro(801, null).isEmpty());
        assertEquals(0, obtener("/api/v1/existencias/corte?fecha=" + reloj.hoy()).at("/totalElementos").asInt());
        rechazar(post("/api/v1/registro-control/documentos"), adjunto, 404);
        assertTrue(propia.startsWith("C"));
    }

    @Test
    void corteIgnoraMovimientosPosterioresYElRegistroAbreConSaldoAnterior() throws Exception {
        fechar("2025-03-10T12:00:00-06:00");
        recibir(901, "10", "5");
        fechar("2025-06-01T12:00:00-06:00");
        vender(9001, 901, "4");
        Mockito.reset(reloj);

        var marzo = obtener("/api/v1/existencias/corte?fecha=2025-03-31").at("/contenido/0");
        assertEquals(10, marzo.get("cantidad").asDouble(), 0);
        assertEquals(50, marzo.get("costoTotal").asDouble(), 0);
        var filas = lista(obtener("/api/v1/fuentes-reporte/registro-control?desde=2025-05-01&hasta=2025-12-31"));
        assertEquals("SALDO_ANTERIOR", filas.getFirst().get("tipoOperacion").asText());
        assertEquals("2025-04-30", filas.getFirst().get("fecha").asText());
        assertEquals(10, filas.getFirst().get("saldoUnidades").asDouble(), 0);
        assertEquals(30, filas.getLast().get("saldoMonto").asDouble(), 0);
        assertEquals("INTERNO", filas.getLast().get("tipoDocumento").asText());
        rechazar(get("/api/v1/fuentes-reporte/registro-control?desde=2025-01-01&hasta=2026-01-01"), null, 400);
    }

    @Test
    void cierreExigeConteoCompletoYJustificacionYNoSeRepite() throws Exception {
        long c1 = recibir(951, "10", "2").at("/lineas/0/contenedorId").asLong();
        long c2 = recibir(952, "4", "3").at("/lineas/0/contenedorId").asLong();
        LocalDate hoy = reloj.hoy();
        long conteo = json.readTree(enviar(post("/api/v1/conteos"), "{\"bodegaId\":%d}".formatted(bodega)))
                .at("/datos/id").asLong();
        contar(conteo, c1, "8");
        enviar(patch("/api/v1/conteos/{id}/aplicar", conteo), null);

        String cierre = """
                {"ejercicio":%d,"fechaCorte":"%s","conteoIds":[%d],"justificaciones":[]}"""
                .formatted(hoy.getYear(), hoy, conteo);
        rechazar(post("/api/v1/cierres").header("Idempotency-Key", "k1"), cierre, 400);
        long segundo = json.readTree(enviar(post("/api/v1/conteos"), "{\"bodegaId\":%d}".formatted(bodega)))
                .at("/datos/id").asLong();
        contar(segundo, c2, "4");
        enviar(patch("/api/v1/conteos/{id}/aplicar", segundo), null);
        String completo = cierre.replace("[" + conteo + "]", "[" + conteo + "," + segundo + "]");
        rechazar(post("/api/v1/cierres").header("Idempotency-Key", "k2"), completo, 400);

        String justificado = completo.replace("\"justificaciones\":[]",
                "\"justificaciones\":[{\"productoId\":951,\"motivo\":\"Faltante\"}]");
        var creado = json.readTree(enviar(post("/api/v1/cierres").header("Idempotency-Key", "k3"), justificado));
        var repetido = json.readTree(enviar(post("/api/v1/cierres").header("Idempotency-Key", "k3"), justificado));
        assertEquals(creado.at("/datos/id"), repetido.at("/datos/id"));
        var faltante = creado.at("/datos/lineas/0");
        assertEquals(-2, faltante.get("diferencia").asDouble(), 0);
        assertEquals(-4, faltante.get("importeDiferencia").asDouble(), 0);
        rechazar(post("/api/v1/cierres").header("Idempotency-Key", "k4"), justificado, 409);

        recibir(951, "100", "9");
        var fisico = lista(obtener("/api/v1/fuentes-reporte/inventario-fisico?fechaCorte=" + hoy));
        assertEquals(2, fisico.size());
        assertEquals("CIERRE", fisico.getFirst().get("origen").asText());
        assertEquals(8, fisico.getFirst().get("cantidad").asDouble(), 0);
        assertEquals(16, fisico.getFirst().get("costoTotal").asDouble(), 0);

        ajena();
        rechazar(post("/api/v1/cierres").header("Idempotency-Key", "k5"), justificado, 404);
        rechazar(get("/api/v1/cierres/" + creado.at("/datos/id").asLong()), null, 404);
    }

    @Test
    void codigoPropioEtiquetasDatosDelContenedorMermaSugeridaYMonto() throws Exception {
        String propia = """
                {"productoId":971,"unidadId":%d,"ubicacionId":%d,"cantidad":10,"precioUnitario":1,
                 "codigoBarras":"PROPIO-%d","codigoNuevo":true,"numeroSerie":"S-1","infoGarantia":"1 año"}"""
                .formatted(unidad, ubicacion, empresa);
        var recepcion = recibirLineas(propia);
        assertEquals("S-1", recepcion.at("/lineas/0/numeroSerie").asText());
        assertEquals("PROPIO-" + empresa, recepcion.at("/lineas/0/codigoBarras").asText());
        rechazar(post("/api/v1/recepciones"), envoltorio(propia), 409);
        rechazar(post("/api/v1/recepciones"), envoltorio(propia.replace("PROPIO-", "INV-")), 400);

        String zpl = enviar(post("/api/v1/etiquetas/lotes/zpl"),
                "{\"recepcionId\":%d}".formatted(recepcion.get("id").asLong()));
        assertTrue(zpl.contains("PROPIO-" + empresa));
        String ids = java.util.stream.LongStream.rangeClosed(1, 501).mapToObj(Long::toString)
                .collect(java.util.stream.Collectors.joining(","));
        rechazar(post("/api/v1/etiquetas/lotes/zpl"), "{\"contenedorIds\":[" + ids + "]}", 400);

        assertEquals(0, obtenerNodo("/api/v1/recepciones/merma-sugerida?productoId=971&cantidad=200").asDouble(), 0);
        enviar(post("/api/v1/config-merma"),
                "{\"productoId\":971,\"tipoMerma\":\"AUTOMATICA\",\"porcentajeMerma\":5}");
        assertEquals(10, obtenerNodo("/api/v1/recepciones/merma-sugerida?productoId=971&cantidad=200").asDouble(), 0);
        recibirLineas("""
                {"productoId":971,"unidadId":%d,"ubicacionId":%d,"cantidad":200,"precioUnitario":1,
                 "aplicarMermaSugerida":true}""".formatted(unidad, ubicacion));
        assertCorte(971, null, "200", "1");

        assertEquals(3, jdbc.queryForObject("""
                SELECT count(*) FROM inv_eventos_outbox WHERE empresa_id = ?
                  AND event_type IN ('inventario.merma.registrada', 'inventario.recepcion.confirmada')
                  AND abs((payload_json::jsonb ->> 'monto')::numeric) IN (10, 200)""", Integer.class, empresa));

        enviar(patch("/api/v1/configuracion-empresa"), "{\"reusarCodigo\":false}");
        rechazar(post("/api/v1/recepciones"), envoltorio("""
                {"productoId":971,"unidadId":%d,"ubicacionId":%d,"cantidad":1,"codigoBarras":"PROPIO-%d"}"""
                .formatted(unidad, ubicacion, empresa)), 400);
        enviar(patch("/api/v1/configuracion-empresa"), "{\"reusarCodigo\":true}");
        recibirLineas("""
                {"productoId":971,"unidadId":%d,"ubicacionId":%d,"cantidad":1,"codigoBarras":"PROPIO-%d"}"""
                .formatted(unidad, ubicacion, empresa));
    }

    private void fechar(String instante) {
        Mockito.doReturn(OffsetDateTime.parse(instante)).when(reloj).ahora();
    }

    private String empresaCodigo() {
        return empresas.findById(empresa).orElseThrow().getCodigo();
    }

    private void ajena() {
        String codigo = "X" + UUID.randomUUID().toString().substring(0, 8);
        empresa = empresas.save(Empresa.builder().codigo(codigo).nombre("Ajena").build()).getId();
        autenticarAdministrador(empresa);
    }

    private String linea(long producto, String cantidad, String precio) {
        return """
                {"productoId":%d,"unidadId":%d,"ubicacionId":%d,"cantidad":%s,"precioUnitario":%s}"""
                .formatted(producto, unidad, ubicacion, cantidad, precio);
    }

    private String envoltorio(String lineas) {
        return "{\"bodegaId\":%d,\"tipoRecepcion\":\"MANUAL\",\"lineas\":[%s]}".formatted(bodega, lineas);
    }

    private JsonNode recibirLineas(String lineas) throws Exception {
        return json.readTree(enviar(post("/api/v1/recepciones"), envoltorio(lineas))).get("datos");
    }

    private JsonNode recibir(long producto, String cantidad, String precio) throws Exception {
        return recibirLineas(linea(producto, cantidad, precio));
    }

    private void vender(long venta, long producto, String cantidad) throws Exception {
        enviar(post("/api/v1/ventas-ajustes"), """
                {"bodegaId":%d,"ventaId":%d,"lineas":[{"productoId":%d,"unidadId":%d,"cantidad":%s}]}
                """.formatted(bodega, venta, producto, unidad, cantidad));
    }

    private Resultado devolver(long venta, long producto, String cantidad) throws Exception {
        var respuesta = ejecutar(post("/api/v1/recepciones"), """
                {"bodegaId":%d,"tipoRecepcion":"DEVOLUCION","referenciaOrigenId":%d,"lineas":[%s]}
                """.formatted(bodega, venta, linea(producto, cantidad, "99")));
        return esperado -> assertEquals(esperado, respuesta.getStatus(), respuesta.getContentAsString());
    }

    private Resultado devolverEn(long venta, long producto, long unidadLinea, String cantidad, String precio)
            throws Exception {
        var respuesta = ejecutar(post("/api/v1/recepciones"), """
                {"bodegaId":%d,"tipoRecepcion":"DEVOLUCION","referenciaOrigenId":%d,"lineas":[{"productoId":%d,
                 "unidadId":%d,"ubicacionId":%d,"cantidad":%s,"precioUnitario":%s}]}
                """.formatted(bodega, venta, producto, unidadLinea, ubicacion, cantidad, precio));
        return esperado -> assertEquals(esperado, respuesta.getStatus(), respuesta.getContentAsString());
    }

    private interface Resultado {
        void andExpect(int estado) throws Exception;
    }

    private void mover(long contenedor, long destino) throws Exception {
        enviar(post("/api/v1/movimientos/contenedores/{id}/mover", contenedor),
                "{\"ubicacionDestinoId\":%d}".formatted(destino));
    }

    private void ajustarPrecio(long contenedor, String precioNuevo) throws Exception {
        double actual = jdbc.queryForObject("SELECT precio_unitario FROM inv_contenedores WHERE id = ?",
                Double.class, contenedor);
        enviar(post("/api/v1/ajustes"), """
                {"bodegaId":%d,"tipoAjusteCodigo":"PRECIO","motivo":"Rebaja",
                 "lineas":[{"contenedorId":%d,"precioNuevo":%s}]}
                """.formatted(bodega, contenedor, BigDecimal.valueOf(actual).add(BigDecimal.ONE).toPlainString()));
    }

    private void contar(long conteo, long contenedor, String cantidad) throws Exception {
        enviar(post("/api/v1/conteos/{id}/lineas", conteo),
                "{\"contenedorId\":%d,\"cantidadContada\":%s}".formatted(contenedor, cantidad));
    }

    private org.springframework.mock.web.MockHttpServletResponse ejecutar(MockHttpServletRequestBuilder peticion,
                                                                         String cuerpo) throws Exception {
        var constructor = peticion.header("Authorization", AUTORIZACION).header("X-Empresa-Id", empresa);
        if (!constructor.buildRequest(new org.springframework.mock.web.MockServletContext()).getHeaders("Idempotency-Key")
                .hasMoreElements()) {
            constructor.header("Idempotency-Key", UUID.randomUUID().toString());
        }
        if (cuerpo != null) constructor.contentType(MediaType.APPLICATION_JSON).content(cuerpo);
        return mockMvc.perform(constructor).andReturn().getResponse();
    }

    private String enviar(MockHttpServletRequestBuilder peticion, String cuerpo) throws Exception {
        var respuesta = ejecutar(peticion, cuerpo);
        assertTrue(respuesta.getStatus() < 300, respuesta.getStatus() + " " + respuesta.getContentAsString());
        return respuesta.getContentAsString();
    }

    private void rechazar(MockHttpServletRequestBuilder peticion, String cuerpo, int estado) throws Exception {
        var respuesta = ejecutar(peticion, cuerpo);
        assertEquals(estado, respuesta.getStatus(), respuesta.getContentAsString());
    }

    private JsonNode obtenerNodo(String ruta) throws Exception {
        return json.readTree(enviar(get(ruta), null)).get("datos");
    }

    private JsonNode obtener(String ruta) throws Exception {
        return obtenerNodo(ruta);
    }

    private static List<JsonNode> lista(JsonNode pagina) {
        var filas = new ArrayList<JsonNode>();
        pagina.get("contenido").forEach(filas::add);
        return filas;
    }

    private List<JsonNode> registro(long producto, Long bodegaId) throws Exception {
        LocalDate hoy = reloj.hoy();
        return lista(obtener("/api/v1/fuentes-reporte/registro-control?desde=" + hoy.minusDays(30) + "&hasta=" + hoy
                + "&productoId=" + producto + (bodegaId == null ? "" : "&bodegaId=" + bodegaId) + "&size=1000"));
    }

    private List<Long> correlativos() {
        return jdbc.queryForList("SELECT correlativo FROM inv_registro_control WHERE empresa_id = ? ORDER BY 1",
                Long.class, empresa);
    }

    private void assertCorte(long producto, Long bodegaId, String cantidad, String costo) throws Exception {
        var fila = obtener("/api/v1/existencias/corte?fecha=" + reloj.hoy() + "&productoId=" + producto
                + (bodegaId == null ? "" : "&bodegaId=" + bodegaId)).at("/contenido/0");
        assertEquals(Double.parseDouble(cantidad), fila.get("cantidad").asDouble(), 0.000001);
        assertEquals(Double.parseDouble(costo), fila.get("costoUnitario").asDouble(), 0.000001);
    }

    private static void assertCuadre(List<JsonNode> filas) {
        double unidades = filas.getFirst().get("saldoUnidades").asDouble();
        double monto = filas.getFirst().get("saldoMonto").asDouble();
        for (JsonNode f : filas.subList(1, filas.size())) {
            unidades += f.get("entradaUnidades").asDouble() - f.get("salidaUnidades").asDouble();
            monto += f.get("entradaMonto").asDouble() - f.get("salidaMonto").asDouble();
            assertEquals(unidades, f.get("saldoUnidades").asDouble(), 0.000001, f.toString());
            assertEquals(monto, f.get("saldoMonto").asDouble(), 0.00001, f.toString());
        }
    }
}
