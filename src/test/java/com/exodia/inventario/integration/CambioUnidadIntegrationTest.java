package com.exodia.inventario.integration;

import com.exodia.inventario.aplicacion.comando.costeo.RelojInventario;
import com.exodia.inventario.infraestructura.integracion.ProductoAdapter;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Tag("integration")
@org.springframework.context.annotation.Import(CanalDeCatalogo.class)
class CambioUnidadIntegrationTest extends EscenarioCoberturaBase {

    private static final String RUTA = "/interno/v1/inventario/cambios-unidad";
    private static final String KG = "1";
    private static final String LB = "0.45359237";

    @Autowired private DataSource datos;
    @MockitoSpyBean private RelojInventario reloj;

    private long kg;
    private long lb;

    @Override
    protected long empresaDelEscenario() {
        return 7601L;
    }

    @BeforeEach
    void unidades() throws Exception {
        autenticarAdministrador(empresa);
        kg = medida("KG", "MASA", KG, 4);
        lb = medida("LB", "MASA", LB, 4);
        unidadBaseDelCatalogo(kg);
    }

    private long medida(String codigo, String magnitud, String factor, int decimales) throws Exception {
        long id = crearUnidad(codigo);
        jdbc.update("UPDATE inv_unidades SET magnitud = ?, factor_referencia = ?, decimales = ? WHERE id = ?",
                magnitud, factor == null ? null : new BigDecimal(factor), decimales, id);
        return id;
    }

    private String cuerpo(long producto, long anterior, String refAnterior, long nueva, String refNueva,
                          String factor, int decimales) {
        return """
                {"productoId": %d, "unidadAnterior": {"id": %d, "factorReferencia": %s},
                 "unidadNueva": {"id": %d, "factorReferencia": %s, "decimales": %d}, "factor": %s,
                 "presentacionAnteriorId": null, "presentaciones": [],
                 "preciosNuevos": [{"precio": 0.95, "incluyeIva": false}]}
                """.formatted(producto, anterior, refAnterior, nueva, refNueva, decimales, factor);
    }

    private String aLibras(long producto) {
        return cuerpo(producto, kg, KG, lb, LB, "2.204622621849", 4);
    }

    private long recibirConLote(long producto, long enUnidad, int cantidad, String precio) throws Exception {
        return enviar(post("/api/v1/recepciones"), """
                {"bodegaId": %d, "tipoRecepcion": "MANUAL", "lineas": [{"productoId": %d, "unidadId": %d,
                 "ubicacionId": %d, "cantidad": %d, "precioUnitario": %s, "numeroLote": "L-CLAV-01"}]}
                """.formatted(bodega, producto, enUnidad, ubicacion, cantidad, precio), 201)
                .at("/lineas/0/contenedorId").asLong();
    }

    private MvcResult put(UUID cambio, String cuerpo) throws Exception {
        return llamar(MockMvcRequestBuilders.put(RUTA + "/" + cambio), cuerpo, null);
    }

    private JsonNode preparar(UUID cambio, String cuerpo) throws Exception {
        return datos(put(cambio, cuerpo), 200);
    }

    private JsonNode aplicar(UUID cambio) throws Exception {
        return enviar(post(RUTA + "/" + cambio + "/aplicar"), null, 200);
    }

    private UUID cambiar(String cuerpo) throws Exception {
        UUID cambio = UUID.randomUUID();
        assertEquals("BLOQUEADO", preparar(cambio, cuerpo).get("estado").asText());
        aplicar(cambio);
        enviar(post(RUTA + "/" + cambio + "/finalizar"), null, 200);
        return cambio;
    }

    private void liberar(UUID cambio, int esperado) throws Exception {
        assertEquals(esperado, llamar(MockMvcRequestBuilders.delete(RUTA + "/" + cambio), null, null)
                .getResponse().getStatus());
    }

    private BigDecimal numero(String sql, Object... parametros) {
        return jdbc.queryForObject(sql, BigDecimal.class, parametros);
    }

    private static void igual(String esperado, BigDecimal obtenido) {
        assertEquals(0, new BigDecimal(esperado).compareTo(obtenido), "esperado " + esperado + " y es " + obtenido);
    }

    private BigDecimal saldo(long contenedor) {
        return numero("SELECT SUM(cantidad) FROM inv_operaciones WHERE contenedor_id = ? AND activo", contenedor);
    }

    private JsonNode corte(long producto, java.time.LocalDate fecha) throws Exception {
        return obtener("/api/v1/existencias/corte?fecha=" + fecha + "&productoId=" + producto).at("/contenido/0");
    }

    @Test
    void clavosDeKilogramoALibraConservanElValor() throws Exception {
        long producto = nuevoProducto();
        doReturn(OffsetDateTime.now().minusDays(2)).when(reloj).ahora();
        long contenedor = recibirConLote(producto, kg, 23, "1.10");
        org.mockito.Mockito.reset(reloj);
        obtener("/api/v1/configuracion-producto/" + producto);
        enviar(post("/api/v1/maximos-minimos"), """
                {"productoId": %d, "bodegaId": %d, "unidadId": %d, "stockMinimo": 5, "stockMaximo": 100,
                 "puntoReorden": 10}
                """.formatted(producto, bodega, kg), 200, 201);
        String codigo = jdbc.queryForObject("SELECT codigo_barras FROM inv_contenedores WHERE id = ?",
                String.class, contenedor);

        JsonNode simulacion = enviar(post(RUTA + "/simulacion"), aLibras(producto), 200);
        assertEquals(0, simulacion.get("bloqueos").size(), simulacion.toString());
        igual("50.7063", simulacion.at("/resumen/contenedores/0/cantidadDespues").decimalValue());
        igual("1.1", simulacion.at("/resumen/costoUnitarioAntes").decimalValue());
        igual("0.498952", simulacion.at("/resumen/costoUnitarioDespues").decimalValue());
        igual("25.3", simulacion.at("/resumen/valorTotalDespues").decimalValue());
        igual("11.0231", simulacion.at("/resumen/maximosMinimos/0/minimoDespues").decimalValue());
        assertEquals(codigo, simulacion.at("/resumen/etiquetas/0").asText());

        UUID cambio = UUID.randomUUID();
        JsonNode preparado = preparar(cambio, aLibras(producto));
        assertEquals("BLOQUEADO", preparado.get("estado").asText());
        assertTrue(preparado.get("numero").isNull(), preparado.toString());
        assertTrue(preparar(cambio, aLibras(producto)).get("numero").isNull());
        assertTrue(obtener(RUTA + "/" + cambio).get("numero").isNull());

        JsonNode aplicado = aplicar(cambio);
        assertEquals("APLICADO", aplicado.get("estado").asText());
        String numeroCambio = aplicado.get("numero").asText();
        assertTrue(numeroCambio.matches("CU-\\d{6}"), numeroCambio);
        assertEquals(numeroCambio, aplicar(cambio).get("numero").asText());
        assertEquals(numeroCambio, obtener(RUTA + "/" + cambio).get("numero").asText());
        // Respuesta perdida: GET dice lo mismo y repetir no vuelve a mover nada.
        assertEquals(aplicado.get("resumen"), obtener(RUTA + "/" + cambio).get("resumen"));
        assertEquals(aplicado.get("resumen"), aplicar(cambio).get("resumen"));
        assertEquals(3, jdbc.queryForObject("SELECT COUNT(*) FROM inv_operaciones WHERE contenedor_id = ?",
                Integer.class, contenedor));

        igual("50.7063", saldo(contenedor));
        assertTrue(obtener("/api/v1/inventario/kardex?productoId=" + producto).get("contenido").toString()
                .contains("\"numeroDocumento\":\"" + numeroCambio + "\""), numeroCambio);
        JsonNode porLote = obtener("/api/v1/inventario/stock/por-lote?productoId=" + producto);
        assertEquals(1, porLote.at("/lotes/totalElementos").asInt(), porLote.toString());
        assertEquals(lb, porLote.at("/lotes/contenido/0/unidadId").asLong());
        igual("50.7063", porLote.at("/lotes/contenido/0/saldo").decimalValue());
        var fila = jdbc.queryForMap("""
                SELECT c.unidad_id, c.codigo_barras, c.numero_lote, c.precio_unitario, e.codigo AS estado
                FROM inv_contenedores c JOIN inv_estados_contenedor e ON e.id = c.estado_id WHERE c.id = ?
                """, contenedor);
        assertEquals(lb, ((Number) fila.get("unidad_id")).longValue());
        assertEquals(codigo, fila.get("codigo_barras"));
        assertEquals("L-CLAV-01", fila.get("numero_lote"));
        assertEquals("DISPONIBLE", fila.get("estado"));
        igual("0.498952", (BigDecimal) fila.get("precio_unitario"));
        igual("25.3", numero("SELECT importe FROM inv_costos_producto WHERE empresa_id = ? AND producto_id = ?",
                empresa, producto));
        igual("0", numero("SELECT SUM(c.importe) FROM inv_costos_operacion c WHERE c.producto_id = ? "
                + "AND c.origen_costo = 'CAMBIO_UNIDAD'", producto));
        assertEquals(lb, jdbc.queryForObject("SELECT unidad_id FROM inv_costos_producto "
                + "WHERE empresa_id = ? AND producto_id = ?", Long.class, empresa, producto));
        igual("220.4623", numero("SELECT stock_maximo FROM inv_maximos_minimos WHERE producto_id = ?", producto));

        var hoy = java.time.LocalDate.now(RelojInventario.ZONA);
        JsonNode ayer = corte(producto, hoy.minusDays(1));
        assertEquals(kg, ayer.get("unidadId").asLong(), ayer.toString());
        igual("23", ayer.get("cantidad").decimalValue());
        JsonNode despues = corte(producto, hoy);
        assertEquals(lb, despues.get("unidadId").asLong());
        igual("50.7063", despues.get("cantidad").decimalValue());

        assertEquals(numeroCambio, jdbc.queryForObject("SELECT numero_documento FROM inv_v_registro "
                + "WHERE producto_id = ? AND tipo_operacion = 'ENTRADA_CAMBIO_UNIDAD'", String.class, producto));
        JsonNode auxiliar = obtener("/api/v1/reportes/auxiliar-inventario?productoId=" + producto
                + "&bodegaId=" + bodega);
        igual("23", auxiliar.get("totalEntradas").decimalValue());
        igual("0", auxiliar.get("totalSalidas").decimalValue());
    }

    @Test
    void mientrasEstaRetenidoNoSeMueveNada() throws Exception {
        long producto = nuevoProducto();
        long contenedor = recibir(producto, kg, ubicacion, 10);
        doReturn(Map.of(producto, new ProductoAdapter.Ficha("CLV-1", "Clavos")))
                .when(productoAdapter).describir(empresa, Set.of(producto));
        UUID cambio = UUID.randomUUID();
        preparar(cambio, aLibras(producto));

        var rechazados = new ArrayList<MvcResult>();
        rechazados.add(llamar(post("/api/v1/recepciones"), """
                {"bodegaId": %d, "tipoRecepcion": "MANUAL", "lineas": [{"productoId": %d, "unidadId": %d,
                 "ubicacionId": %d, "cantidad": 1, "precioUnitario": 1}]}
                """.formatted(bodega, producto, kg, ubicacion), UUID.randomUUID().toString()));
        rechazados.add(llamar(post("/api/v1/picking"), """
                {"bodegaId": %d, "tipoPicking": "GENERAL", "lineas": [{"productoId": %d, "unidadId": %d,
                 "cantidadSolicitada": 1}]}""".formatted(bodega, producto, kg), UUID.randomUUID().toString()));
        rechazados.add(llamar(post("/api/v1/ventas-ajustes"), venta(producto, kg, 1),
                UUID.randomUUID().toString()));
        rechazados.add(llamar(post("/api/v1/ajustes"), """
                {"bodegaId": %d, "tipoAjusteCodigo": "CANTIDAD", "lineas": [{"contenedorId": %d,
                 "cantidadNueva": 1}]}""".formatted(bodega, contenedor), null));
        // Estas dos no pasan por la política: las detiene el disparador.
        rechazados.add(llamar(post("/api/v1/mermas"),
                "{\"contenedorId\": %d, \"cantidadMerma\": 1}".formatted(contenedor), null));
        rechazados.add(llamar(post("/api/v1/reservas"), """
                {"contenedorId": %d, "cantidadReservada": 1, "tipoReferencia": "VENTA", "referenciaId": 1}
                """.formatted(contenedor), null));

        for (MvcResult resultado : rechazados) {
            String respuesta = resultado.getResponse().getContentAsString();
            assertEquals(409, resultado.getResponse().getStatus(), respuesta);
            assertTrue(respuesta.contains("Producto en cambio de unidad (en preparación)"), respuesta);
        }
        // La ruta del disparador no conoce la ficha; la de la aplicación sí.
        assertTrue(rechazados.get(0).getResponse().getContentAsString()
                .contains("(en preparación): CLV-1 · Clavos"), rechazados.get(0).getResponse()
                .getContentAsString());

        igual("10", saldo(contenedor));

        liberar(cambio, 200);
        liberar(cambio, 200);
        assertEquals("LIBERADO", obtener(RUTA + "/" + cambio).get("estado").asText());
        recibir(producto, kg, ubicacion, 1);
        datos(llamar(post(RUTA + "/" + cambio + "/aplicar"), null, null), 409);

        UUID otro = UUID.randomUUID();
        preparar(otro, aLibras(producto));
        String numeroCambio = aplicar(otro).get("numero").asText();
        for (MvcResult resultado : List.of(
                llamar(post("/api/v1/ventas-ajustes"), venta(producto, lb, 1), UUID.randomUUID().toString()),
                llamar(post("/api/v1/mermas"), "{\"contenedorId\": %d, \"cantidadMerma\": 1}".formatted(contenedor),
                        null))) {
            String respuesta = resultado.getResponse().getContentAsString();
            assertEquals(409, resultado.getResponse().getStatus(), respuesta);
            assertTrue(respuesta.contains("Producto en cambio de unidad (" + numeroCambio + ")"), respuesta);
        }
    }

    @Test
    void cadaBloqueoSeInformaConSuDocumento() throws Exception {
        long reserva = nuevoProducto();
        long contenedor = recibir(reserva, kg, ubicacion, 10);
        enviar(post("/api/v1/reservas"), """
                {"contenedorId": %d, "cantidadReservada": 1, "tipoReferencia": "VENTA", "referenciaId": 1}
                """.formatted(contenedor), 200, 201);
        esperaBloqueo(reserva, aLibras(reserva), "RESERVA_ACTIVA", "INV");

        long picking = nuevoProducto();
        recibir(picking, kg, ubicacion, 10);
        crearPicking(picking, kg, 2, null);
        esperaBloqueo(picking, aLibras(picking), "PICKING_ABIERTO", "PKG");

        long traslado = nuevoProducto();
        recibir(traslado, kg, ubicacion, 10);
        enviar(post("/api/v1/transferencias"), """
                {"bodegaOrigenId": %d, "bodegaDestinoId": %d, "tipoTransferencia": "POR_PRODUCTO",
                 "lineas": [{"productoId": %d, "unidadId": %d, "cantidadSolicitada": 2}]}
                """.formatted(bodega, crearBodega(), traslado, kg), 200, 201);
        esperaBloqueo(traslado, aLibras(traslado), "TRASLADO_ABIERTO", "TRF");

        long conteo = nuevoProducto();
        long contado = recibir(conteo, kg, ubicacion, 10);
        long idConteo = enviar(post("/api/v1/conteos"), "{\"bodegaId\": %d}".formatted(bodega), 200, 201)
                .get("id").asLong();
        enviar(post("/api/v1/conteos/" + idConteo + "/lineas"),
                "{\"contenedorId\": %d, \"cantidadContada\": 10}".formatted(contado), 200, 201);
        esperaBloqueo(conteo, aLibras(conteo), "CONTEO_EN_PROGRESO", "CNT");

        long documento = nuevoProducto();
        long pendiente = recibir(documento, kg, ubicacion, 10);
        jdbc.update("UPDATE inv_recepciones SET estado = 'BORRADOR' WHERE id IN "
                + "(SELECT recepcion_id FROM inv_recepcion_lineas WHERE contenedor_id = ?)", pendiente);
        esperaBloqueo(documento, aLibras(documento), "DOCUMENTO_PENDIENTE", "REC");

        long inexacto = nuevoProducto();
        recibir(inexacto, kg, ubicacion, 3);
        long unidadContable = medida("PZ", "CONTEO", "1", 0);
        esperaBloqueo(inexacto, cuerpo(inexacto, kg, KG, unidadContable, "1", "0.5", 0),
                "CONVERSION_NO_EXACTA", "INV");

        long activo = nuevoProducto();
        recibir(activo, kg, ubicacion, 3);
        UUID primero = UUID.randomUUID();
        preparar(primero, aLibras(activo));
        esperaBloqueo(activo, aLibras(activo), "CAMBIO_ACTIVO", "en preparación");
        liberar(primero, 200);
    }

    private void esperaBloqueo(long producto, String cuerpo, String codigo, String prefijo) throws Exception {
        UUID cambio = UUID.randomUUID();
        JsonNode respuesta = preparar(cambio, cuerpo);
        assertEquals("RECHAZADO", respuesta.get("estado").asText(), respuesta.toString());
        List<String> vistos = new ArrayList<>();
        respuesta.get("bloqueos").forEach(b -> vistos.add(b.get("codigo").asText()));
        assertEquals(List.of(codigo), vistos.stream().distinct().toList(), respuesta.toString());
        assertTrue(respuesta.at("/bloqueos/0/referencia").asText().startsWith(prefijo), respuesta.toString());
        // Un rechazo no retiene el producto ni deja rastro.
        datos(llamar(MockMvcRequestBuilders.get(RUTA + "/" + cambio), null, null), 404);
    }

    @Test
    void elMismoIdConOtrosDatosYLosEstadosDeSalida() throws Exception {
        long producto = nuevoProducto();
        recibir(producto, kg, ubicacion, 10);
        UUID cambio = UUID.randomUUID();
        liberar(cambio, 204);
        preparar(cambio, aLibras(producto));
        datos(put(cambio, aLibras(producto).replace("0.95", "0.96")), 409);
        datos(llamar(post(RUTA + "/" + cambio + "/finalizar"), null, null), 409);
        aplicar(cambio);
        liberar(cambio, 409);
        assertEquals("FINALIZADO",
                enviar(post(RUTA + "/" + cambio + "/finalizar"), null, 200).get("estado").asText());
        assertEquals("FINALIZADO",
                enviar(post(RUTA + "/" + cambio + "/finalizar"), null, 200).get("estado").asText());
    }

    @Test
    void unCambioInversoRecuperaCantidadYValor() throws Exception {
        long producto = nuevoProducto();
        long contenedor = recibirConLote(producto, kg, 23, "1.10");
        long caja = crearUnidad("CJ");
        enviar(post("/api/v1/conversiones-unidad"), """
                {"unidadOrigenId": %d, "unidadDestinoId": %d, "factorConversion": 10,
                 "tipoOperacion": "MULTIPLICAR", "productoId": %d}""".formatted(caja, kg, producto), 201);

        cambiar(aLibras(producto));
        igual("22.046226", numero("SELECT factor_conversion FROM inv_conversiones WHERE producto_id = ? "
                + "AND activo AND unidad_origen_id = ? AND unidad_destino_id = ?", producto, caja, lb));
        cambiar(cuerpo(producto, lb, LB, kg, KG, "0.45359237", 4));

        igual("23", saldo(contenedor));
        igual("25.3", numero("SELECT importe FROM inv_costos_producto WHERE empresa_id = ? AND producto_id = ?",
                empresa, producto));
        igual("10", numero("SELECT factor_conversion FROM inv_conversiones WHERE producto_id = ? "
                + "AND activo AND unidad_origen_id = ? AND unidad_destino_id = ?", producto, caja, kg));
    }

    @Test
    void laDevolucionDeUnaVentaAnteriorEntraEnLaBaseVigente() throws Exception {
        long producto = nuevoProducto();
        long contenedor = recibir(producto, kg, ubicacion, 25);
        long venta = nuevoProducto();
        long orden = enviar(post("/api/v1/picking"), """
                {"bodegaId": %d, "tipoPicking": "ORDEN_VENTA", "tipoReferencia": "VENTA", "referenciaId": %d,
                 "lineas": [{"productoId": %d, "unidadId": %d, "cantidadSolicitada": 2}]}
                """.formatted(bodega, venta, producto, kg), 201).get("id").asLong();
        enviar(patch("/api/v1/picking/" + orden + "/ejecutar"), null, 200);
        cambiar(aLibras(producto));
        unidadBaseDelCatalogo(lb);

        assertEquals(kg, obtener("/api/v1/ventas-ajustes/salidas/" + venta).at("/lineas/0/unidadId").asLong());
        String devolucion = """
                {"bodegaId": %d, "tipoRecepcion": "DEVOLUCION", "referenciaOrigenId": %d, "lineas": [
                 {"productoId": %d, "unidadId": %d, "ubicacionId": %d, "cantidad": %d}]}""";
        datos(llamar(post("/api/v1/recepciones"),
                devolucion.formatted(bodega, venta, producto, kg, ubicacion, 3), UUID.randomUUID().toString()), 400);
        JsonNode recibido = enviar(post("/api/v1/recepciones"),
                devolucion.formatted(bodega, venta, producto, kg, ubicacion, 2), 201);
        assertEquals(lb, recibido.at("/lineas/0/unidadId").asLong(), recibido.toString());
        igual("4.4092", recibido.at("/lineas/0/cantidad").decimalValue());
        igual("50.7063", saldo(contenedor));
    }

    @Test
    void unConteoAnteriorAlCambioNoSirveParaCerrarDespues() throws Exception {
        long producto = nuevoProducto();
        long contenedor = recibir(producto, kg, ubicacion, 10);
        long conteo = enviar(post("/api/v1/conteos"), "{\"bodegaId\": %d}".formatted(bodega), 200, 201)
                .get("id").asLong();
        enviar(post("/api/v1/conteos/" + conteo + "/lineas"),
                "{\"contenedorId\": %d, \"cantidadContada\": 10}".formatted(contenedor), 200, 201);
        enviar(patch("/api/v1/conteos/" + conteo + "/aplicar"), null, 200);
        cambiar(aLibras(producto));

        var hoy = java.time.LocalDate.now(RelojInventario.ZONA);
        JsonNode error = enviar(post("/api/v1/cierres"), """
                {"ejercicio": %d, "fechaCorte": "%s", "conteoIds": [%d]}
                """.formatted(hoy.getYear(), hoy, conteo), 400);
        assertTrue(error.toString().contains("anterior al cambio de unidad CU-"), error.toString());
    }

    @Test
    void elRegistroDeControlDiceLaUnidadAunqueNoHayaFilasDelCambio() throws Exception {
        long producto = nuevoProducto();
        doReturn(OffsetDateTime.now().minusDays(2)).when(reloj).ahora();
        recibir(producto, kg, ubicacion, 10);
        enviar(post("/api/v1/ventas-ajustes"), venta(producto, kg, 10), 200, 201);
        org.mockito.Mockito.reset(reloj);
        cambiar(aLibras(producto));
        recibir(producto, lb, ubicacion, 5);

        var hoy = java.time.LocalDate.now(RelojInventario.ZONA);
        assertEquals(List.of(kg, kg, kg, lb), unidadesDelRegistro(producto, hoy.minusDays(5), hoy));
        // La fila de saldo anterior, en cero, toma la unidad del periodo.
        assertEquals(List.of(lb, lb), unidadesDelRegistro(producto, hoy, hoy));
    }

    private List<Long> unidadesDelRegistro(long producto, java.time.LocalDate desde, java.time.LocalDate hasta)
            throws Exception {
        var unidades = new ArrayList<Long>();
        obtener("/api/v1/fuentes-reporte/registro-control?desde=" + desde + "&hasta=" + hasta + "&productoId="
                + producto).get("contenido").forEach(f -> unidades.add(f.get("unidadId").asLong()));
        return unidades;
    }

    @Test
    void cadaEmpresaNumeraSoloLoAplicadoSinHuecos() throws Exception {
        for (long otra : new long[] {7603L, 7604L}) {
            empresa = otra;
            jdbc.update("INSERT INTO inv_empresas (id, codigo, nombre) VALUES (?, ?, ?) ON CONFLICT DO NOTHING",
                    otra, "COB-" + otra, "Empresa " + otra);
            autenticarAdministrador(otra);
            bodega = crearBodega();
            ubicacion = crearUbicacion(bodega, "GENERAL", true);
            unidades();
            long producto = nuevoProducto();
            recibir(producto, kg, ubicacion, 10);
            for (int i = 0; i < 2; i++) {
                UUID cancelado = UUID.randomUUID();
                preparar(cancelado, aLibras(producto));
                liberar(cancelado, 200);
            }
            UUID cambio = UUID.randomUUID();
            preparar(cambio, aLibras(producto));
            assertEquals("CU-000001", aplicar(cambio).get("numero").asText());
            assertEquals("CU-000001", aplicar(cambio).get("numero").asText());
            enviar(post(RUTA + "/" + cambio + "/finalizar"), null, 200);

            long segundo = nuevoProducto();
            recibir(segundo, kg, ubicacion, 10);
            UUID siguiente = UUID.randomUUID();
            preparar(siguiente, aLibras(segundo));
            assertEquals("CU-000002", aplicar(siguiente).get("numero").asText());
        }
    }

    @Test
    void elUsuarioLeeElNumeroDelCambioAplicado() throws Exception {
        long producto = nuevoProducto();
        recibir(producto, kg, ubicacion, 10);
        UUID cambio = UUID.randomUUID();
        preparar(cambio, aLibras(producto));
        String numero = aplicar(cambio).get("numero").asText();
        String lectura = "/api/v1/inventario/cambios-unidad/" + cambio;
        assertEquals(numero, obtener(lectura).get("numero").asText());
        datos(llamar(MockMvcRequestBuilders.get("/api/v1/inventario/cambios-unidad/" + UUID.randomUUID()),
                null, null), 404);
    }

    @Test
    void otraEmpresaNoVeNiTocaElCambio() throws Exception {
        long producto = nuevoProducto();
        recibir(producto, kg, ubicacion, 10);
        UUID cambio = UUID.randomUUID();
        preparar(cambio, aLibras(producto));
        long propia = empresa;

        empresa = 7602L;
        jdbc.update("INSERT INTO inv_empresas (id, codigo, nombre) VALUES (?, ?, ?) ON CONFLICT DO NOTHING",
                empresa, "COB-7602", "Empresa 7602");
        autenticarAdministrador(empresa);
        datos(llamar(MockMvcRequestBuilders.get(RUTA + "/" + cambio), null, null), 404);
        datos(llamar(post(RUTA + "/" + cambio + "/aplicar"), null, null), 404);
        liberar(cambio, 204);
        datos(llamar(post(RUTA + "/simulacion"), aLibras(producto), null), 404);

        empresa = propia;
        autenticarAdministrador(empresa);
        assertEquals("BLOQUEADO", obtener(RUTA + "/" + cambio).get("estado").asText());
        liberar(cambio, 200);
    }

    @Test
    void soloElTokenDeCatalogoParticipaEnElCambio() throws Exception {
        String ruta = RUTA + "/" + UUID.randomUUID();
        mockMvc.perform(MockMvcRequestBuilders.get(ruta).header("Authorization", AUTORIZACION))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(MockMvcRequestBuilders.get(ruta)
                        .header("Authorization", "Bearer " + CanalDeCatalogo.sinAcciones(empresa)))
                .andExpect(status().isForbidden());
    }

    @Test
    void prepararEsperaALaOperacionEnCurso() throws Exception {
        long producto = nuevoProducto();
        long contenedor = recibir(producto, kg, ubicacion, 10);
        UUID cambio = UUID.randomUUID();
        CompletableFuture<JsonNode> preparacion;
        try (Connection otra = datos.getConnection()) {
            otra.setAutoCommit(false);
            try (var insertar = otra.prepareStatement("""
                    INSERT INTO inv_reservas (empresa_id, contenedor_id, codigo_barras, producto_id, bodega_id,
                        cantidad_reservada, tipo_referencia, referencia_id)
                    SELECT empresa_id, id, codigo_barras, producto_id, bodega_id, 1, 'VENTA', 1
                    FROM inv_contenedores WHERE id = ?""")) {
                insertar.setLong(1, contenedor);
                insertar.executeUpdate();
            }
            preparacion = enParalelo(() -> preparar(cambio, aLibras(producto)));
            var enEspera = preparacion;
            assertThrows(TimeoutException.class, () -> enEspera.get(1, TimeUnit.SECONDS));
            otra.commit();
        }
        JsonNode respuesta = preparacion.get(20, TimeUnit.SECONDS);
        assertEquals("RECHAZADO", respuesta.get("estado").asText(), respuesta.toString());
        assertEquals("RESERVA_ACTIVA", respuesta.at("/bloqueos/0/codigo").asText());
    }

    @Test
    void laOperacionQueLlegaDuranteElCandadoSeRechaza() throws Exception {
        long producto = nuevoProducto();
        long contenedor = recibir(producto, kg, ubicacion, 10);
        CompletableFuture<MvcResult> merma;
        try (Connection otra = datos.getConnection()) {
            otra.setAutoCommit(false);
            try (var sentencia = otra.createStatement()) {
                sentencia.execute("SELECT pg_advisory_xact_lock(hashtextextended('inv-bloqueo:" + empresa + ":"
                        + producto + "', 0))");
                sentencia.execute("""
                        INSERT INTO inv_cambios_unidad (empresa_id, cambio_id, producto_id, unidad_anterior_id,
                            unidad_nueva_id, factor_numerador, factor_denominador, decimales, consecutivo, numero,
                            estado, huella, resultado)
                        VALUES (%d, gen_random_uuid(), %d, %d, %d, 1, 1, 4, 999999, 'CU-999999', 'BLOQUEADO',
                            repeat('0', 64), '{}')""".formatted(empresa, producto, kg, lb));
            }
            merma = enParalelo(() -> llamar(post("/api/v1/mermas"),
                    "{\"contenedorId\": %d, \"cantidadMerma\": 1}".formatted(contenedor), null));
            var enEspera = merma;
            assertThrows(TimeoutException.class, () -> enEspera.get(1, TimeUnit.SECONDS));
            otra.commit();
        }
        assertEquals(409, merma.get(20, TimeUnit.SECONDS).getResponse().getStatus());
        igual("10", saldo(contenedor));
        jdbc.update("DELETE FROM inv_cambios_unidad WHERE empresa_id = ? AND numero = 'CU-999999'", empresa);
    }

    private interface Llamada<T> {
        T hacer() throws Exception;
    }

    private static <T> CompletableFuture<T> enParalelo(Llamada<T> llamada) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return llamada.hacer();
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
    }
}
