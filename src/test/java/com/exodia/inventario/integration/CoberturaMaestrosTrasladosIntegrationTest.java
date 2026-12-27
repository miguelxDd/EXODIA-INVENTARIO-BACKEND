package com.exodia.inventario.integration;

import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.domain.modelo.catalogo.Empresa;
import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;
import com.exodia.inventario.domain.modelo.catalogo.Unidad;
import com.exodia.inventario.repository.catalogo.BodegaRepository;
import com.exodia.inventario.repository.catalogo.EmpresaRepository;
import com.exodia.inventario.repository.catalogo.UbicacionRepository;
import com.exodia.inventario.repository.catalogo.UnidadRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

@Tag("integration")
@AutoConfigureMockMvc
class CoberturaMaestrosTrasladosIntegrationTest extends BaseIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper json;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private EmpresaRepository empresas;
    @Autowired private BodegaRepository bodegas;
    @Autowired private UbicacionRepository ubicaciones;
    @Autowired private UnidadRepository unidades;

    private long empresa;
    private long sesion;
    private long bodega;
    private long otraBodega;
    private long ubicacion;
    private long segundaUbicacion;
    private long destino;
    private long unidad;
    private long caja;

    @BeforeEach
    void escenario() {
        String marca = UUID.randomUUID().toString().substring(0, 8);
        Empresa nueva = empresas.save(Empresa.builder().codigo("CC-" + marca).nombre("Cobertura " + marca).build());
        empresa = nueva.getId();
        entrarComo(empresa);
        Bodega origen = bodegas.save(Bodega.builder().empresa(nueva).codigo("B1").nombre("Uno").build());
        Bodega segunda = bodegas.save(Bodega.builder().empresa(nueva).codigo("B2").nombre("Dos").build());
        bodega = origen.getId();
        otraBodega = segunda.getId();
        ubicacion = ubicaciones.save(Ubicacion.builder().bodega(origen).codigo("U1").nombre("U1").build()).getId();
        segundaUbicacion = ubicaciones.save(Ubicacion.builder().bodega(origen).codigo("U2").nombre("U2").build()).getId();
        destino = ubicaciones.save(Ubicacion.builder().bodega(segunda).codigo("U3").nombre("U3").build()).getId();
        unidad = unidades.save(Unidad.builder().empresa(nueva).codigo("UND").nombre("Unidad").abreviatura("u").build()).getId();
        caja = unidades.save(Unidad.builder().empresa(nueva).codigo("CJ").nombre("Caja").abreviatura("cj").build()).getId();
    }

    // ── #7 borrados seguros ──

    @Test
    void noDesactivaLoQueEstaEnUsoYSiLoLibre() throws Exception {
        long contenedor = recibir(1, 10, null, null);

        for (String ruta : List.of("/api/v1/bodegas/" + bodega, "/api/v1/ubicaciones/" + ubicacion,
                "/api/v1/unidades/" + unidad)) {
            JsonNode error = llamar(HttpMethod.DELETE, ruta + "/desactivar", null, 409);
            assertEquals("INV-030", error.at("/codigoError").asText());
            assertTrue(error.at("/mensaje").asText().contains("1 contenedor con existencias"), error.toString());
        }

        entrarComo(empresaAjena());
        llamar(HttpMethod.DELETE, "/api/v1/bodegas/" + bodega + "/desactivar", null, 404);
        llamar(HttpMethod.DELETE, "/api/v1/ubicaciones/" + ubicacion + "/desactivar", null, 404);
        llamar(HttpMethod.DELETE, "/api/v1/unidades/" + unidad + "/desactivar", null, 404);
        entrarComo(empresa);

        ajustar(contenedor, 0);
        llamar(HttpMethod.DELETE, "/api/v1/ubicaciones/" + ubicacion + "/desactivar", null, 204);
        llamar(HttpMethod.DELETE, "/api/v1/unidades/" + unidad + "/desactivar", null, 204);
        llamar(HttpMethod.DELETE, "/api/v1/bodegas/" + bodega + "/desactivar", null, 204);
        llamar(HttpMethod.DELETE, "/api/v1/bodegas/" + bodega + "/desactivar", null, 404);
    }

    @Test
    void noDesactivaBodegaConTrasladoAbiertoNiConversionConExistencias() throws Exception {
        long contenedor = recibir(1, 10, null, null);
        long conversion = llamar(HttpMethod.POST, "/api/v1/conversiones-unidad", """
                {"unidadOrigenId": %d, "unidadDestinoId": %d, "factorConversion": 2, "tipoOperacion": "MULTIPLICAR"}
                """.formatted(unidad, caja), 201).at("/datos/id").asLong();
        traslado(contenedor, 1, 3);

        JsonNode error = llamar(HttpMethod.DELETE, "/api/v1/bodegas/" + otraBodega + "/desactivar", null, 409);
        assertTrue(error.at("/mensaje").asText().contains("1 traslado abierto"), error.toString());

        llamar(HttpMethod.POST, "/api/v1/inventario/conversiones", """
                {"contenedorId": %d, "unidadDestinoId": %d, "cantidadOrigen": 4}
                """.formatted(contenedor, caja), 201);
        llamar(HttpMethod.DELETE, "/api/v1/conversiones-unidad/" + conversion + "/desactivar", null, 409);

        JsonNode calculo = llamar(HttpMethod.GET, "/api/v1/conversiones-unidad/calculo?unidadOrigenId=" + unidad
                + "&unidadDestinoId=" + caja + "&cantidad=5", null, 200);
        assertEquals(0, new BigDecimal("10").compareTo(calculo.at("/datos/cantidadDestino").decimalValue()));
        JsonNode inversa = llamar(HttpMethod.GET, "/api/v1/conversiones-unidad/calculo?unidadOrigenId=" + caja
                + "&unidadDestinoId=" + unidad + "&cantidad=5", null, 200);
        assertEquals(0, new BigDecimal("2.5").compareTo(inversa.at("/datos/cantidadDestino").decimalValue()));
    }

    // ── #8 lotes ──

    @Test
    void corrigeLoteYVencimientoSinTocarElKardexYCambiaElOrdenFefo() throws Exception {
        long primero = recibir(7, 5, "A-1", "2030-01-01");
        long segundo = recibir(7, 5, "B-2", "2031-01-01");
        long lote = numero("SELECT lote_id FROM inv_contenedores WHERE id = ?", segundo);
        assertEquals(primero, primerFefo(7));

        llamar(HttpMethod.PATCH, "/api/v1/lotes/" + lote, "{\"fechaVencimiento\": \"2029-01-01\"}", 400);
        JsonNode duplicado = llamar(HttpMethod.PATCH, "/api/v1/lotes/" + lote,
                "{\"numeroLote\": \"A-1\", \"motivo\": \"error\"}", 409);
        assertEquals("INV-031", duplicado.at("/codigoError").asText());

        String correccion = "{\"numeroLote\": \"B-9\", \"fechaVencimiento\": \"2029-01-01\", \"motivo\": \"etiqueta mal\"}";
        llamar(HttpMethod.PATCH, "/api/v1/lotes/" + lote, correccion, 200);
        llamar(HttpMethod.PATCH, "/api/v1/lotes/" + lote, correccion, 200);

        assertEquals(segundo, primerFefo(7));
        assertEquals(1, numero("SELECT COUNT(*) FROM inv_contenedores WHERE id = ? AND numero_lote = 'B-9'", segundo));
        assertEquals(1, numero("SELECT COUNT(*) FROM inv_operaciones WHERE contenedor_id = ? AND numero_lote = 'B-2'", segundo));
        assertEquals(1, numero("SELECT COUNT(*) FROM inv_auditoria WHERE entidad = 'Lote' AND entidad_id = ?", lote));

        entrarComo(empresaAjena());
        llamar(HttpMethod.PATCH, "/api/v1/lotes/" + lote, correccion, 404);
    }

    // ── #10 traslados ──

    @Test
    void editaElBorradorYValidaLosContenedores() throws Exception {
        long contenedor = recibir(1, 10, null, null);
        long traslado = traslado(contenedor, 1, 3);
        String ruta = "/api/v1/transferencias/" + traslado + "/lineas";

        llamar(HttpMethod.PUT, ruta, lineas(contenedor, 1, 11), 422);
        llamar(HttpMethod.PUT, ruta, lineas(contenedor, 2, 1), 400);
        llamar(HttpMethod.PUT, ruta, lineas(999_999, 1, 1), 404);
        JsonNode editado = llamar(HttpMethod.PUT, ruta, lineas(contenedor, 1, 7), 200);
        llamar(HttpMethod.PUT, ruta, lineas(contenedor, 1, 7), 200);
        assertEquals(1, editado.at("/datos/lineas").size());
        assertEquals(1, numero("SELECT COUNT(*) FROM inv_transferencia_lineas WHERE transferencia_id = ?", traslado));

        entrarComo(empresaAjena());
        llamar(HttpMethod.PUT, ruta, lineas(contenedor, 1, 7), 404);
        entrarComo(empresa);

        llamar(HttpMethod.PATCH, "/api/v1/transferencias/" + traslado + "/confirmar", null, 200);
        llamar(HttpMethod.PUT, ruta, lineas(contenedor, 1, 2), 400);
    }

    @Test
    void cierraConFaltantesUnaSolaVez() throws Exception {
        long contenedor = recibir(1, 10, null, null);
        long traslado = despachado(contenedor, 1, 10);
        recibirTraslado(traslado, contenedor, 4, 200);
        String ruta = "/api/v1/transferencias/" + traslado + "/cierre-forzado";

        entrarComo(empresaAjena());
        llamar(HttpMethod.PATCH, ruta, "{\"motivo\": \"x\"}", 404);
        entrarComo(empresa);
        llamar(HttpMethod.PATCH, ruta, "{}", 400);

        JsonNode cerrado = llamar(HttpMethod.PATCH, ruta, "{\"motivo\": \"se perdio en el camion\"}", 200);
        assertEquals("CIERRE_FORZADO", cerrado.at("/datos/estadoCodigo").asText());
        llamar(HttpMethod.PATCH, ruta, "{\"motivo\": \"otra vez\"}", 400);
        recibirTraslado(traslado, contenedor, 1, 400);

        long ajuste = cerrado.at("/datos/ajusteCierreId").asLong();
        assertEquals(6, numero("SELECT -SUM(cantidad_ajuste)::bigint FROM inv_ajuste_lineas WHERE ajuste_id = ?", ajuste));
        assertEquals(4, numero("SELECT SUM(cantidad)::bigint FROM inv_operaciones WHERE empresa_id = ?", empresa));
    }

    @Test
    void cierreYRecepcionSimultaneosNoDuplicanStock() throws Exception {
        long contenedor = recibir(1, 10, null, null);
        long traslado = despachado(contenedor, 1, 10);

        List<Integer> estados = aLaVez(
                () -> estado(HttpMethod.PATCH, "/api/v1/transferencias/" + traslado + "/cierre-forzado",
                        "{\"motivo\": \"faltante\"}"),
                () -> estado(HttpMethod.PATCH, "/api/v1/transferencias/" + traslado + "/recibir",
                        recepcionDe(contenedor, 10)));

        assertEquals(1, estados.stream().filter(e -> e == 200).count(), estados.toString());
        long saldo = numero("SELECT SUM(cantidad)::bigint FROM inv_operaciones WHERE empresa_id = ?", empresa);
        assertEquals(estados.get(1) == 200 ? 10 : 0, saldo);
    }

    @Test
    void reservaAlConfirmarYLiberaAlDespacharOCancelar() throws Exception {
        long contenedor = recibir(1, 10, null, null);
        long porProducto = traslado(contenedor, 1, 8, "POR_PRODUCTO");
        long segundo = traslado(contenedor, 1, 8, "POR_PRODUCTO");

        llamar(HttpMethod.PATCH, "/api/v1/transferencias/" + porProducto + "/confirmar?reservar=true", null, 200);
        llamar(HttpMethod.PATCH, "/api/v1/transferencias/" + porProducto + "/confirmar?reservar=true", null, 400);
        estado(HttpMethod.PATCH, "/api/v1/transferencias/" + segundo + "/confirmar?reservar=true", null);
        assertEquals(8, reservado(contenedor));

        llamar(HttpMethod.PATCH, "/api/v1/transferencias/" + porProducto + "/despachar", null, 200);
        assertEquals(0, reservado(contenedor));
        assertEquals(1, numero("SELECT COUNT(*) FROM inv_reservas WHERE referencia_id = ? AND estado = 'CUMPLIDA'", porProducto));

        llamar(HttpMethod.PATCH, "/api/v1/configuracion-empresa", "{\"reservarTraslados\": true}", 200);
        long porContenedor = traslado(contenedor, 1, 2);
        llamar(HttpMethod.PATCH, "/api/v1/transferencias/" + porContenedor + "/confirmar", null, 200);
        assertEquals(2, reservado(contenedor));
        llamar(HttpMethod.PATCH, "/api/v1/transferencias/" + porContenedor + "/cancelar", null, 200);
        assertEquals(0, reservado(contenedor));
    }

    // ── #12 maximos y minimos ──

    @Test
    void calculaElEstadoYRecalculaAPeticion() throws Exception {
        recibir(1, 10, null, null);
        maximoMinimo(1, bodega, 20, 30);
        maximoMinimo(1, otraBodega, 1, 30);
        maximoMinimo(2, bodega, 1, 5);

        JsonNode todos = llamar(HttpMethod.GET, "/api/v1/maximos-minimos", null, 200);
        assertEquals(3, todos.at("/datos").size());
        assertEquals(1, llamar(HttpMethod.GET, "/api/v1/maximos-minimos?bodegaId=" + bodega + "&productoId=1&estado=DEBAJO",
                null, 200).at("/datos").size());
        assertEquals(3, llamar(HttpMethod.GET, "/api/v1/maximos-minimos/resumen", null, 200).at("/datos/debajo").asInt());

        List<Integer> estados = aLaVez(
                () -> estado(HttpMethod.POST, "/api/v1/maximos-minimos/recalculo", null),
                () -> estado(HttpMethod.POST, "/api/v1/maximos-minimos/recalculo", null));
        assertEquals(List.of(200, 200), estados);
        assertEquals(3, numero("SELECT COUNT(*) FROM inv_maximos_minimos WHERE empresa_id = ? AND ultima_verificacion IS NOT NULL", empresa));

        entrarComo(empresaAjena());
        assertEquals(0, llamar(HttpMethod.GET, "/api/v1/maximos-minimos", null, 200).at("/datos").size());
    }

    // ── #14 movimientos en bloque ──

    @Test
    void mueveEnBloqueTodoONada() throws Exception {
        long primero = recibir(7, 5, "L-1", "2030-01-01");
        long segundo = recibir(7, 5, "L-1", "2030-01-01");
        long vacio = recibir(1, 5, null, null);
        ajustar(vacio, 0);
        long lote = numero("SELECT lote_id FROM inv_contenedores WHERE id = ?", primero);
        String ruta = "/api/v1/movimientos/lotes";

        llamar(HttpMethod.POST, ruta, "{\"ubicacionDestinoId\": %d, \"contenedorIds\": [%d, %d]}"
                .formatted(segundaUbicacion, primero, vacio), 400);
        assertEquals(ubicacion, numero("SELECT ubicacion_id FROM inv_contenedores WHERE id = ?", primero));
        llamar(HttpMethod.POST, ruta, "{\"ubicacionDestinoId\": %d}".formatted(segundaUbicacion), 400);

        String porLote = "{\"ubicacionDestinoId\": %d, \"loteId\": %d}".formatted(segundaUbicacion, lote);
        entrarComo(empresaAjena());
        llamar(HttpMethod.POST, ruta, porLote, 404);
        entrarComo(empresa);

        assertEquals(2, llamar(HttpMethod.POST, ruta, porLote, 200).at("/datos/total").asInt());
        llamar(HttpMethod.POST, ruta, porLote, 400);
        assertEquals(segundaUbicacion, numero("SELECT ubicacion_id FROM inv_contenedores WHERE id = ?", segundo));

        long recepcion = numero("SELECT recepcion_id FROM inv_recepcion_lineas WHERE contenedor_id = ?", segundo);
        assertEquals(1, llamar(HttpMethod.POST, ruta, "{\"ubicacionDestinoId\": %d, \"recepcionId\": %d}"
                .formatted(ubicacion, recepcion), 200).at("/datos/total").asInt());
    }

    // ── #15 consultas ──

    @Test
    void filtraElConsolidadoElKardexYTotalizaElValor() throws Exception {
        recibir(1, 10, null, null);
        recibir(2, 3, null, null);

        String base = "/api/v1/inventario/stock/consolidado";
        assertEquals(2, llamar(HttpMethod.GET, base + "?productoIds=1,2&ubicacionId=" + ubicacion, null, 200)
                .at("/datos/contenido").size());
        assertEquals(1, llamar(HttpMethod.GET, base + "?productoId=2", null, 200).at("/datos/contenido").size());
        assertEquals(0, llamar(HttpMethod.GET, base + "?ubicacionId=" + destino, null, 200).at("/datos/contenido").size());
        JsonNode total = llamar(HttpMethod.GET, base + "/total", null, 200);
        assertEquals(0, new BigDecimal("26").compareTo(total.at("/datos/valorTotal").decimalValue()));
        assertEquals(2, llamar(HttpMethod.GET, "/api/v1/inventario/stock/agrupado?productoIds=1,2&bodegaIds="
                + bodega + "," + otraBodega, null, 200).at("/datos").size());

        String kardex = "/api/v1/inventario/kardex";
        assertEquals(2, llamar(HttpMethod.GET, kardex + "?tipoOperacion=RECEPCION", null, 200)
                .at("/datos/contenido").size());
        assertEquals(1, llamar(HttpMethod.GET, kardex + "?productoIds=2&ubicacionId=" + ubicacion, null, 200)
                .at("/datos/contenido").size());

        entrarComo(empresaAjena());
        assertEquals(0, llamar(HttpMethod.GET, base + "?productoIds=1,2", null, 200).at("/datos/contenido").size());
        assertEquals(0, llamar(HttpMethod.GET, kardex, null, 200).at("/datos/contenido").size());
    }

    // ── #16 motivos de ajuste ──

    @Test
    void elAjusteUsaUnMotivoDeLaEmpresa() throws Exception {
        long contenedor = recibir(1, 10, null, null);
        String alta = "{\"codigo\": \"ROTURA\", \"nombre\": \"Rotura\"}";
        long motivo = llamar(HttpMethod.POST, "/api/v1/motivos-ajuste", alta, 201).at("/datos/id").asLong();
        llamar(HttpMethod.POST, "/api/v1/motivos-ajuste", alta, 409);
        llamar(HttpMethod.PATCH, "/api/v1/motivos-ajuste/" + motivo, "{\"nombre\": \"Rotura en bodega\"}", 200);

        String ajuste = """
                {"bodegaId": %d, "tipoAjusteCodigo": "CANTIDAD", "motivoAjusteId": %d,
                 "lineas": [{"contenedorId": %d, "cantidadNueva": 9}]}
                """.formatted(bodega, motivo, contenedor);
        JsonNode creado = llamar(HttpMethod.POST, "/api/v1/ajustes", ajuste, 201);
        assertEquals("Rotura en bodega", creado.at("/datos/motivo").asText());
        assertEquals(motivo, creado.at("/datos/motivoAjusteId").asLong());

        long ajena = empresaAjena();
        entrarComo(ajena);
        llamar(HttpMethod.GET, "/api/v1/motivos-ajuste/" + motivo, null, 404);
        assertEquals(0, llamar(HttpMethod.GET, "/api/v1/motivos-ajuste", null, 200).at("/datos").size());
        entrarComo(empresa);

        llamar(HttpMethod.DELETE, "/api/v1/motivos-ajuste/" + motivo + "/desactivar", null, 204);
        llamar(HttpMethod.POST, "/api/v1/ajustes", ajuste.replace(": 9}", ": 8}"), 404);
    }

    // ── #17 codigos preimpresos ──

    @Test
    void reservaRangosSinRepetirCodigos() throws Exception {
        List<Callable> pedidos = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            pedidos.add(() -> llamar(HttpMethod.POST, "/api/v1/etiquetas/rangos", "{\"cantidad\": 25}", 201)
                    .at("/datos/codigos").toString());
        }
        List<String> codigos = new ArrayList<>();
        for (String lote : aLaVez(pedidos.toArray(Callable[]::new))) {
            json.readTree(lote).forEach(c -> codigos.add(c.asText()));
        }
        assertEquals(100, codigos.stream().distinct().count());

        String clave = UUID.randomUUID().toString();
        String uno = conClave("/api/v1/etiquetas/rangos", "{\"cantidad\": 2}", clave);
        assertEquals(uno, conClave("/api/v1/etiquetas/rangos", "{\"cantidad\": 2}", clave));
        assertNotEquals(uno, conClave("/api/v1/etiquetas/rangos", "{\"cantidad\": 2}", UUID.randomUUID().toString()));
        llamar(HttpMethod.POST, "/api/v1/etiquetas/rangos", "{\"cantidad\": 501}", 400);
    }

    // ── apoyo ──

    private interface Callable extends java.util.concurrent.Callable<String> {
    }

    @SafeVarargs
    private <T> List<T> aLaVez(java.util.concurrent.Callable<T>... tareas) throws Exception {
        try (var hilos = Executors.newFixedThreadPool(tareas.length)) {
            var salida = new CountDownLatch(1);
            List<Future<T>> futuros = new ArrayList<>();
            for (var tarea : tareas) {
                futuros.add(hilos.submit(() -> {
                    salida.await();
                    return tarea.call();
                }));
            }
            salida.countDown();
            List<T> resultados = new ArrayList<>();
            for (var futuro : futuros) {
                resultados.add(futuro.get());
            }
            return resultados;
        }
    }

    private void entrarComo(long id) {
        sesion = id;
        autenticarEmpresa(id);
    }

    private long empresaAjena() {
        String marca = UUID.randomUUID().toString().substring(0, 8);
        return empresas.save(Empresa.builder().codigo("AJ-" + marca).nombre("Ajena " + marca).build()).getId();
    }

    private org.springframework.test.web.servlet.MvcResult enviar(HttpMethod metodo, String ruta, String cuerpo,
                                                                  String clave) throws Exception {
        var peticion = request(metodo, java.net.URI.create(ruta))
                .header("Authorization", AUTORIZACION)
                .header("X-Empresa-Id", sesion);
        if (cuerpo != null) {
            peticion.contentType(MediaType.APPLICATION_JSON).content(cuerpo);
        }
        if (clave != null) {
            peticion.header("Idempotency-Key", clave);
        }
        return mockMvc.perform(peticion).andReturn();
    }

    private JsonNode llamar(HttpMethod metodo, String ruta, String cuerpo, int esperado) throws Exception {
        var respuesta = enviar(metodo, ruta, cuerpo, null).getResponse();
        assertEquals(esperado, respuesta.getStatus(), ruta + " " + respuesta.getContentAsString());
        String texto = respuesta.getContentAsString();
        return texto.isEmpty() ? json.createObjectNode() : json.readTree(texto);
    }

    private int estado(HttpMethod metodo, String ruta, String cuerpo) throws Exception {
        return enviar(metodo, ruta, cuerpo, null).getResponse().getStatus();
    }

    private String conClave(String ruta, String cuerpo, String clave) throws Exception {
        return json.readTree(enviar(HttpMethod.POST, ruta, cuerpo, clave).getResponse().getContentAsString())
                .at("/datos/codigos").toString();
    }

    private long recibir(long producto, int cantidad, String lote, String vence) throws Exception {
        String extra = lote == null ? "" : ", \"numeroLote\": \"%s\", \"fechaVencimiento\": \"%s\"".formatted(lote, vence);
        var respuesta = enviar(HttpMethod.POST, "/api/v1/recepciones", """
                {"bodegaId": %d, "tipoRecepcion": "MANUAL",
                 "lineas": [{"productoId": %d, "unidadId": %d, "ubicacionId": %d, "cantidad": %d,
                             "precioUnitario": 2%s}]}
                """.formatted(bodega, producto, unidad, ubicacion, cantidad, extra),
                UUID.randomUUID().toString()).getResponse();
        assertEquals(201, respuesta.getStatus(), respuesta.getContentAsString());
        return numero("SELECT MAX(id) FROM inv_contenedores WHERE empresa_id = ?", empresa);
    }

    private void ajustar(long contenedor, int cantidad) throws Exception {
        llamar(HttpMethod.POST, "/api/v1/ajustes", """
                {"bodegaId": %d, "tipoAjusteCodigo": "CANTIDAD", "motivo": "prueba",
                 "lineas": [{"contenedorId": %d, "cantidadNueva": %d}]}
                """.formatted(bodega, contenedor, cantidad), 201);
    }

    private String lineas(long contenedor, long producto, int cantidad) {
        return "{\"lineas\": [{\"productoId\": %d, \"unidadId\": %d, \"contenedorId\": %d, \"cantidadSolicitada\": %d}]}"
                .formatted(producto, unidad, contenedor, cantidad);
    }

    private long traslado(long contenedor, long producto, int cantidad) throws Exception {
        return traslado(contenedor, producto, cantidad, "POR_CONTENEDOR");
    }

    private long traslado(long contenedor, long producto, int cantidad, String tipo) throws Exception {
        String porContenedor = tipo.equals("POR_CONTENEDOR") ? "\"contenedorId\": " + contenedor + "," : "";
        return llamar(HttpMethod.POST, "/api/v1/transferencias", """
                {"bodegaOrigenId": %d, "bodegaDestinoId": %d, "tipoTransferencia": "%s",
                 "lineas": [{"productoId": %d, "unidadId": %d, %s "cantidadSolicitada": %d}]}
                """.formatted(bodega, otraBodega, tipo, producto, unidad, porContenedor, cantidad), 201)
                .at("/datos/id").asLong();
    }

    private long despachado(long contenedor, long producto, int cantidad) throws Exception {
        long traslado = traslado(contenedor, producto, cantidad);
        llamar(HttpMethod.PATCH, "/api/v1/transferencias/" + traslado + "/confirmar", null, 200);
        llamar(HttpMethod.PATCH, "/api/v1/transferencias/" + traslado + "/despachar", null, 200);
        return traslado;
    }

    private String recepcionDe(long contenedor, int cantidad) {
        return "{\"ubicacionDestinoId\": %d, \"contenedores\": [{\"contenedorId\": %d, \"cantidadRecibida\": %d}]}"
                .formatted(destino, contenedor, cantidad);
    }

    private void recibirTraslado(long traslado, long contenedor, int cantidad, int esperado) throws Exception {
        llamar(HttpMethod.PATCH, "/api/v1/transferencias/" + traslado + "/recibir",
                recepcionDe(contenedor, cantidad), esperado);
    }

    private void maximoMinimo(long producto, long enBodega, int minimo, int maximo) throws Exception {
        llamar(HttpMethod.POST, "/api/v1/maximos-minimos", """
                {"productoId": %d, "bodegaId": %d, "unidadId": %d, "stockMinimo": %d, "stockMaximo": %d}
                """.formatted(producto, enBodega, unidad, minimo, maximo), 201);
    }

    private long primerFefo(long producto) throws Exception {
        return numero("""
                SELECT c.id FROM inv_contenedores c WHERE c.empresa_id = ? AND c.producto_id = %d
                ORDER BY c.fecha_vencimiento, c.id LIMIT 1
                """.formatted(producto), empresa);
    }

    private long reservado(long contenedor) {
        return numero("""
                SELECT COALESCE(SUM(cantidad_reservada - cantidad_cumplida), 0)::bigint FROM inv_reservas
                WHERE contenedor_id = ? AND estado IN ('PENDIENTE', 'PARCIAL')
                """, contenedor);
    }

    private long numero(String sql, Object parametro) {
        return jdbc.queryForObject(sql, Long.class, parametro);
    }
}
