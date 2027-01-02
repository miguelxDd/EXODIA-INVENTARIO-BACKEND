package com.exodia.inventario.integration;

import com.exodia.inventario.aplicacion.comando.consignacion.LiquidacionConsignacionService;
import com.exodia.inventario.aplicacion.consulta.SaldoAlCorteQueryService;
import com.exodia.inventario.domain.enums.TipoOperacionCodigo;
import com.exodia.inventario.domain.enums.TipoReferencia;
import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.exception.ConsumoYaLiquidadoException;
import com.exodia.inventario.infraestructura.integracion.ComprasAdapter;
import com.exodia.inventario.interfaz.dto.request.LiquidarConsignacionRequest;
import com.exodia.inventario.repository.catalogo.BodegaRepository;
import com.exodia.inventario.repository.catalogo.UbicacionRepository;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;
import com.exodia.sesion.prueba.TokensDePrueba;
import com.exodia.sesion.servicio.FuenteClaves;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import java.util.Set;
import java.util.Optional;
import java.time.Instant;
import com.exodia.sesion.prueba.SesionesDePrueba;

@Tag("integration")
@AutoConfigureMockMvc
class ConsignacionIntegrationTest extends EventosNotificacionesBase {

    private static final TokensDePrueba TOKENS = new TokensDePrueba();
    private static final long PRODUCTO = 9301;

    @TestConfiguration
    static class Claves {
        @Bean
        @Primary
        FuenteClaves claves() {
            return TOKENS.claves();
        }
    }

    @Autowired private MockMvc mvc;
    @Autowired private BodegaRepository bodegaRepository;
    @Autowired private UbicacionRepository ubicacionRepository;
    @Autowired private ContenedorRepository contenedorRepository;
    @Autowired private LiquidacionConsignacionService liquidaciones;
    @Autowired private SaldoAlCorteQueryService cortes;

    private final ObjectMapper lector = new ObjectMapper();
    private final LocalDate hoy = LocalDate.now(ZoneId.of("America/El_Salvador"));
    private Escenario e;
    private long empresa;
    private Bodega consigna;
    private Ubicacion estante;

    @BeforeEach
    void preparar() {
        e = escenario();
        empresa = e.empresa().getId();
        autenticarEmpresa(empresa);
        consigna = Bodega.builder().empresa(e.empresa()).codigo("CG").nombre("Consignación").build();
        consigna.setEsConsignacion(true);
        consigna = bodegaRepository.save(consigna);
        estante = ubicacionRepository.save(
                Ubicacion.builder().bodega(consigna).codigo("CG1").nombre("Estante").build());
    }

    @Test
    void entraSinCostoYSinMezclarseConLoPropio() throws Exception {
        var propio = contenedor(e, PRODUCTO, null, "5");
        BigDecimal antes = cortes.valor(empresa, hoy).saldo();

        var recibido = recibir("CONSIGNACION", consigna.getId(), estante.getId(), "");
        assertThat(recibido.estado()).as(recibido.cuerpo()).isEqualTo(201);

        assertThat(cortes.valor(empresa, hoy).saldo()).isEqualByComparingTo(antes);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM inv_costos_operacion WHERE empresa_id = ?", Long.class,
                empresa)).isEqualTo(1);
        assertThat(eventos(e, "inventario.recepcion.valorizada")).hasSize(1);
        assertThat(jdbc.queryForObject("SELECT cantidad FROM inv_costos_producto WHERE empresa_id = ?",
                BigDecimal.class, empresa)).isEqualByComparingTo("5");

        var stock = datos(pedir(get("/api/v1/inventario/stock/consolidado").header("Authorization", AUTORIZACION)));
        assertThat(stock.get("contenido")).hasSize(2);
        assertThat(stock.get("contenido").findValues("consignanteId")).extracting(JsonNode::asText)
                .containsExactly("55");

        assertThat(recibir("CONSIGNACION", e.bodega().getId(), e.ubicacion().getId(), "").estado()).isEqualTo(400);
        assertThat(recibir("SALDO_INICIAL", consigna.getId(), estante.getId(), "").estado()).isEqualTo(400);
        assertThat(recibir("CONSIGNACION", consigna.getId(), estante.getId(), ",\"precioUnitario\":2").estado())
                .isEqualTo(400);
        assertThat(propio.getConsignanteId()).isNull();
    }

    @Test
    void liquidarCompraLoConsumidoSinMoverExistencias() throws Exception {
        var contenedor = consignado();
        en(() -> operaciones.crearOperacion(contenedor, TipoOperacionCodigo.AJUSTE_VENTA, new BigDecimal("4"),
                "venta", TipoReferencia.VENTA, 801L, null));
        assertThat(eventos(e, "inventario.salida.valorizada")).isEmpty();

        var pendientes = datos(pedir(consumos(consigna.getId(), servicio(empresa, "consultar"))));
        assertThat(pendientes).hasSize(1);
        assertThat(pendientes.get(0).get("cantidadBase").decimalValue()).isEqualByComparingTo("4");
        long movimiento = pendientes.get(0).get("movimientoId").asLong();

        String cuerpo = """
                {"referencia":"consignacion-1-1","movimientos":[{"movimientoId":%d,"precioUnitario":2.50}]}
                """.formatted(movimiento);
        var primera = pedir(liquidar(cuerpo, empresa));
        assertThat(primera.estado()).as(primera.cuerpo()).isEqualTo(200);
        assertThat(datos(primera).get("total").decimalValue()).isEqualByComparingTo("10");

        assertThat(datos(pedir(liquidar(cuerpo, empresa)))).isEqualTo(datos(primera));
        assertThat(pedir(liquidar(cuerpo.replace("consignacion-1-1", "consignacion-1-2"), empresa)).estado())
                .isEqualTo(409);
        assertThat(pedir(liquidar(cuerpo.replace("2.50", "3"), empresa)).estado()).isEqualTo(409);

        assertThat(saldo(contenedor)).isEqualByComparingTo("6");
        assertThat(cortes.valor(empresa, hoy).saldo()).isEqualByComparingTo("0");
        assertThat(jdbc.queryForObject("SELECT SUM(importe) FROM inv_costos_operacion WHERE empresa_id = ?",
                BigDecimal.class, empresa)).isEqualByComparingTo("0");
        assertThat(eventos(e, "inventario.recepcion.valorizada")).singleElement().satisfies(n -> {
            assertThat(n.at("/datos/atributos/naturaleza").asText()).isEqualTo("COMPRA");
            assertThat(n.at("/datos/importes/costo").asText()).isEqualTo("10.00");
        });
        assertThat(eventos(e, "inventario.salida.valorizada")).singleElement().satisfies(n -> {
            assertThat(n.at("/datos/atributos/naturaleza").asText()).isEqualTo("VENTA");
            assertThat(n.at("/datos/importes/costo").asText()).isEqualTo("10.00");
        });
        assertThat(datos(pedir(consumos(consigna.getId(), servicio(empresa, "consultar"))))).isEmpty();
    }

    @Test
    void empresaAjenaProveedorEquivocadoYPermisos() throws Exception {
        var contenedor = consignado();
        long movimiento = consumir(contenedor, "1");
        var otra = escenario().empresa().getId();
        String cuerpo = "{\"referencia\":\"x\",\"proveedorId\":55,\"movimientos\":[{\"movimientoId\":%d,\"precioUnitario\":1}]}"
                .formatted(movimiento);

        assertThat(pedir(liquidar(cuerpo, otra)).estado()).isEqualTo(404);
        assertThat(pedir(consumos(consigna.getId(), servicio(otra, "consultar"))).estado()).isEqualTo(404);
        assertThat(pedir(liquidar(cuerpo.replace("55", "56"), empresa)).estado()).isEqualTo(400);
        assertThat(pedir(consumos(consigna.getId(), servicio(empresa, "liquidar"))).estado()).isEqualTo(403);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM inv_consumos_liquidados WHERE empresa_id = ?",
                Long.class, empresa)).isZero();
    }

    @Test
    void dosLiquidacionesSimultaneasDelMismoConsumoSoloUnaCompra() throws Exception {
        var contenedor = consignado();
        var linea = new LiquidarConsignacionRequest.Linea(consumir(contenedor, "3"), new BigDecimal("2"));
        var salida = new CountDownLatch(1);
        try (var hilos = Executors.newFixedThreadPool(2)) {
            var futuros = List.of("c-1", "c-2").stream().map(referencia -> hilos.submit((Callable<Boolean>) () -> {
                salida.await();
                try {
                    liquidaciones.liquidar(empresa,
                            new LiquidarConsignacionRequest(referencia, null, null, List.of(linea)));
                    return true;
                } catch (ConsumoYaLiquidadoException repetido) {
                    return false;
                }
            })).toList();
            salida.countDown();
            assertThat(List.of(futuros.get(0).get(), futuros.get(1).get())).containsExactlyInAnyOrder(true, false);
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM inv_liquidaciones_consignacion WHERE empresa_id = ?",
                Long.class, empresa)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM inv_costos_operacion WHERE empresa_id = ?",
                Long.class, empresa)).isEqualTo(2);
        assertThat(saldo(contenedor)).isEqualByComparingTo("7");
    }

    @Test
    void laOrdenDeUnaLiquidacionNoSeRecibeFisicamente() throws Exception {
        when(comprasAdapter.consultarOrden(empresa, 40L)).thenReturn(new ComprasAdapter.OrdenCompra(40L, 55L,
                "APROBADA", List.of(new ComprasAdapter.LineaOrden(PRODUCTO, new BigDecimal("10"))), "OC-000040",
                consigna.getId()));

        String cuerpo = """
                {"bodegaId":%d,"tipoRecepcion":"ORDEN_COMPRA","referenciaOrigenId":40,"lineas":[{"productoId":%d,
                "unidadId":%d,"ubicacionId":%d,"cantidad":10}]}
                """.formatted(e.bodega().getId(), PRODUCTO, e.unidad().getId(), e.ubicacion().getId());
        var respuesta = pedir(post("/api/v1/recepciones").header("Authorization", AUTORIZACION)
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo));

        assertThat(respuesta.estado()).as(respuesta.cuerpo()).isEqualTo(400);
        assertThat(respuesta.cuerpo()).contains("consignación");
    }

    @Test
    void devolverAlProveedorNoEsConsumoNiSePaga() throws Exception {
        var contenedor = consignado();
        autenticarConDevolucion();
        String cuerpo = """
                {"bodegaId":%d,"proveedorId":55,"lineas":[{"contenedorId":%d,"cantidad":4}]}
                """.formatted(consigna.getId(), contenedor.getId());

        var primera = pedir(devolver(cuerpo, "dev-1"));
        assertThat(primera.estado()).as(primera.cuerpo()).isEqualTo(201);
        assertThat(datos(pedir(devolver(cuerpo, "dev-1")))).isEqualTo(datos(primera));

        assertThat(saldo(contenedor)).isEqualByComparingTo("6");
        assertThat(pedir(devolver(cuerpo.replace(":4}", ":7}"), "dev-2")).estado()).isEqualTo(422);
        assertThat(pedir(devolver(cuerpo.replace("55", "56"), "dev-3")).estado()).isEqualTo(400);
        assertThat(datos(pedir(consumos(consigna.getId(), servicio(empresa, "consultar"))))).isEmpty();
        var devueltos = datos(pedir(get("/interno/v1/consignaciones/devoluciones")
                .header("Authorization", "Bearer " + servicio(empresa, "consultar"))
                .param("bodegaId", consigna.getId().toString()).param("desde", hoy.toString())
                .param("hasta", hoy.toString())));
        assertThat(devueltos).hasSize(1);
        assertThat(devueltos.get(0).get("cantidadBase").decimalValue()).isEqualByComparingTo("4");
        assertThat(devueltos.get(0).get("numero").asText()).startsWith("DC-");
        autenticarAdministrador(empresa);
        var agrupado = datos(pedir(get("/api/v1/inventario/stock/agrupado")
                .header("Authorization", AUTORIZACION)));
        assertThat(agrupado.toString()).contains("cantidadPropia");
    }

    @Test
    void laDevolucionDelClienteAntesDeLiquidarReviertElConsumo() throws Exception {
        var contenedor = consignado();
        en(() -> operaciones.crearOperacion(contenedor, TipoOperacionCodigo.AJUSTE_VENTA, new BigDecimal("4"),
                "venta", TipoReferencia.VENTA, 901L, null));
        long movimiento = datos(pedir(consumos(consigna.getId(), servicio(empresa, "consultar")))).get(0)
                .get("movimientoId").asLong();
        autenticarEmpresa(empresa);

        assertThat(devolucionDeCliente(e.bodega().getId(), e.ubicacion().getId(), 1).estado()).isEqualTo(400);
        var vuelve = devolucionDeCliente(consigna.getId(), estante.getId(), 3);
        assertThat(vuelve.estado()).as(vuelve.cuerpo()).isEqualTo(201);
        assertThat(devolucionDeCliente(consigna.getId(), estante.getId(), 2).estado()).isEqualTo(400);

        var pendientes = datos(pedir(consumos(consigna.getId(), servicio(empresa, "consultar"))));
        assertThat(pendientes.get(0).get("cantidadBase").decimalValue()).isEqualByComparingTo("1");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM inv_costos_operacion WHERE empresa_id = ?", Long.class,
                empresa)).isZero();

        String vieja = "{\"referencia\":\"r-1\",\"movimientos\":[{\"movimientoId\":%d,\"precioUnitario\":2,\"cantidadBase\":4}]}"
                .formatted(movimiento);
        assertThat(pedir(liquidar(vieja, empresa)).estado()).isEqualTo(409);
        var liquidada = pedir(liquidar(vieja.replace(",\"cantidadBase\":4", ""), empresa));
        assertThat(datos(liquidada).get("total").decimalValue()).isEqualByComparingTo("2");

        autenticarEmpresa(empresa);
        assertThat(devolucionDeCliente(consigna.getId(), estante.getId(), 1).estado()).isEqualTo(400);
        var propia = devolucionDeCliente(e.bodega().getId(), e.ubicacion().getId(), 1);
        assertThat(propia.estado()).as(propia.cuerpo()).isEqualTo(201);
        assertThat(cortes.valor(empresa, hoy).saldo()).isEqualByComparingTo("2");
    }

    private Respuesta devolucionDeCliente(Long bodega, Long ubicacion, int cantidad) throws Exception {
        String cuerpo = """
                {"bodegaId":%d,"tipoRecepcion":"DEVOLUCION","referenciaOrigenId":901,"lineas":[{"productoId":%d,
                "unidadId":%d,"ubicacionId":%d,"cantidad":%d}]}
                """.formatted(bodega, PRODUCTO, e.unidad().getId(), ubicacion, cantidad);
        return pedir(post("/api/v1/recepciones").header("Authorization", AUTORIZACION)
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    private MockHttpServletRequestBuilder devolver(String cuerpo, String clave) {
        return post("/api/v1/inventario/consignaciones/devoluciones").header("Authorization", AUTORIZACION)
                .header("Idempotency-Key", clave).contentType(MediaType.APPLICATION_JSON).content(cuerpo);
    }

    private void autenticarConDevolucion() {
        when(accesos.consultar(AUTORIZACION.substring(7))).thenReturn(Optional.of(SesionesDePrueba.conModulos(1L,
                empresa, List.of("inventario"), Instant.now().plusSeconds(600),
                jdbc.queryForObject("SELECT codigo FROM inv_empresas WHERE id = ?", String.class, empresa),
                jdbc.queryForObject("SELECT nombre FROM inv_empresas WHERE id = ?", String.class, empresa), false,
                Set.of("inventario.consignacion.devolver"), null, null, null, null)));
    }

    private Contenedor consignado() throws Exception {
        var recibido = recibir("CONSIGNACION", consigna.getId(), estante.getId(), "");
        long id = datos(recibido).at("/lineas/0/contenedorId").asLong();
        return contenedorRepository.findById(id).map(c -> {
            var copia = new Contenedor[1];
            en(() -> {
                var fresco = contenedorRepository.findById(id).orElseThrow();
                fresco.getEmpresa().getNombre();
                fresco.getBodega().getCodigo();
                fresco.getUbicacion().getCodigo();
                fresco.getUnidad().getNombre();
                fresco.getEstado().getCodigo();
                copia[0] = fresco;
            });
            return copia[0];
        }).orElseThrow();
    }

    private long consumir(Contenedor c, String cantidad) {
        mover(c, TipoOperacionCodigo.AJUSTE_NEGATIVO, cantidad);
        return jdbc.queryForObject("SELECT MAX(id) FROM inv_operaciones WHERE contenedor_id = ?", Long.class,
                c.getId());
    }

    private BigDecimal saldo(Contenedor c) {
        return jdbc.queryForObject("SELECT SUM(cantidad) FROM inv_operaciones WHERE contenedor_id = ? AND activo",
                BigDecimal.class, c.getId());
    }

    private Respuesta recibir(String tipo, Long bodega, Long ubicacion, String extra) throws Exception {
        String cuerpo = """
                {"bodegaId":%d,"tipoRecepcion":"%s","proveedorId":55,"lineas":[{"productoId":%d,"unidadId":%d,
                "ubicacionId":%d,"cantidad":10%s}]}
                """.formatted(bodega, tipo, PRODUCTO, e.unidad().getId(), ubicacion, extra);
        return pedir(post("/api/v1/recepciones").header("Authorization", AUTORIZACION)
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    private static String servicio(long deEmpresa, String accion) {
        return TOKENS.firmar(TokensDePrueba.claims("compras", "inventario", "inventario.consignacion." + accion)
                .claim("emp", deEmpresa).build());
    }

    private MockHttpServletRequestBuilder consumos(Long bodega, String token) {
        return get("/interno/v1/consignaciones/consumos").header("Authorization", "Bearer " + token)
                .param("bodegaId", bodega.toString()).param("desde", hoy.toString()).param("hasta", hoy.toString());
    }

    private MockHttpServletRequestBuilder liquidar(String cuerpo, long deEmpresa) {
        return post("/interno/v1/consignaciones/liquidaciones")
                .header("Authorization", "Bearer " + servicio(deEmpresa, "liquidar"))
                .contentType(MediaType.APPLICATION_JSON).content(cuerpo);
    }

    private record Respuesta(int estado, String cuerpo) {}

    private Respuesta pedir(MockHttpServletRequestBuilder pedido) throws Exception {
        var respuesta = mvc.perform(pedido).andReturn().getResponse();
        return new Respuesta(respuesta.getStatus(), respuesta.getContentAsString(StandardCharsets.UTF_8));
    }

    private JsonNode datos(Respuesta respuesta) throws Exception {
        return lector.readTree(respuesta.cuerpo()).get("datos");
    }
}
