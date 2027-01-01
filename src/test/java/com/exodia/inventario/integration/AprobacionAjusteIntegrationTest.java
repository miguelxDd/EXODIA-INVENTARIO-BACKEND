package com.exodia.inventario.integration;

import com.exodia.inventario.domain.modelo.catalogo.*;
import com.exodia.inventario.repository.catalogo.*;
import com.exodia.sesion.autorizacion.Alcance;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

@Tag("integration")
@AutoConfigureMockMvc
class AprobacionAjusteIntegrationTest extends BaseIntegrationTest {

    private static final String BODEGUERO = "b".repeat(43);
    private static final String SUPERVISOR = "v".repeat(43);
    private static final String OTRO_SUPERVISOR = "w".repeat(43);
    private static final Set<String> PIDE = Set.of("inventario.ajuste.consultar", "inventario.ajuste.crear",
            "inventario.stock.consultar", "inventario.recepcion.crear", "inventario.parametro.consultar",
            "inventario.parametro.gestionar");

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper json;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private EmpresaRepository empresas;
    @Autowired private BodegaRepository bodegas;
    @Autowired private UbicacionRepository ubicaciones;
    @Autowired private UnidadRepository unidades;

    private Empresa empresa;
    private Long bodegaId;
    private Long ubicacionId;
    private Long unidadId;

    private record Response(int estado, JsonNode cuerpo) {
        JsonNode datos() {
            return cuerpo.get("datos");
        }

        String error() {
            return cuerpo.path("codigoError").asText();
        }
    }

    @BeforeEach
    void setUp() throws Exception {
        String codigo = "AP-" + UUID.randomUUID().toString().substring(0, 8);
        empresa = empresas.save(Empresa.builder().codigo(codigo).nombre("Aprobaciones").build());
        var bodega = bodegas.save(Bodega.builder().empresa(empresa).codigo("B1").nombre("Bodega central").build());
        bodegaId = bodega.getId();
        ubicacionId = ubicaciones.save(Ubicacion.builder().bodega(bodega).codigo("U1").nombre("Ubicacion").build())
                .getId();
        unidadId = unidades.save(Unidad.builder().empresa(empresa).codigo("UND").nombre("Unidad")
                .abreviatura("und").build()).getId();
        sesion(BODEGUERO, 10, PIDE, Alcance.TOTAL);
        var supervisor = new java.util.HashSet<>(PIDE);
        supervisor.add("inventario.ajuste.aprobar");
        sesion(SUPERVISOR, 20, supervisor, Alcance.TOTAL);
        sesion(OTRO_SUPERVISOR, 30, supervisor, Alcance.TOTAL);
    }

    @Test
    void elSupervisorApruebaLoQuePidioElBodegueroYNoLoSuyo() throws Exception {
        configurar("SOBRE_UMBRAL", "5", null);
        long contenedor = recepcionar(700, "50", "2.00");

        var menor = ajustar(BODEGUERO, contenedor, "45");
        assertThat(menor.datos().get("estado").asText()).isEqualTo("APLICADO");
        assertThat(stock(contenedor)).isEqualByComparingTo("45");

        var pedido = ajustar(BODEGUERO, contenedor, "25");
        assertThat(pedido.estado()).isEqualTo(201);
        assertThat(pedido.datos().get("estado").asText()).isEqualTo("PENDIENTE");
        assertThat(pedido.datos().get("solicitadoPor").asLong()).isEqualTo(10);
        assertThat(stock(contenedor)).isEqualByComparingTo("45");
        long id = pedido.datos().get("id").asLong();
        long version = pedido.datos().get("version").asLong();
        assertThat(movimientos(id)).isZero();
        assertThat(eventos()).singleElement().satisfies(datos -> assertThat(datos)
                .contains("\"ajusteId\":" + id).contains("\"unidades\":20").contains("\"solicitadoPor\":10"));

        assertThat(aprobar(BODEGUERO, id, version).estado()).isEqualTo(403);

        var propio = ajustar(SUPERVISOR, contenedor, "30");
        long propioId = propio.datos().get("id").asLong();
        long propioVersion = propio.datos().get("version").asLong();
        var rechazado = aprobar(SUPERVISOR, propioId, propioVersion);
        assertThat(rechazado.estado()).isEqualTo(409);
        assertThat(rechazado.error()).isEqualTo("INV-048");
        assertThat(rechazar(SUPERVISOR, propioId, propioVersion, "no").error()).isEqualTo("INV-048");

        assertThat(aprobar(SUPERVISOR, id, version + 7).error()).isEqualTo("INV-008");

        var aprobado = aprobar(SUPERVISOR, id, version);
        assertThat(aprobado.estado()).isEqualTo(200);
        assertThat(aprobado.datos().get("estado").asText()).isEqualTo("APLICADO");
        assertThat(aprobado.datos().get("resueltoPor").asLong()).isEqualTo(20);
        assertThat(aprobado.datos().get("lineas").get(0).get("cantidadAjuste").decimalValue())
                .isEqualByComparingTo("-20");
        assertThat(stock(contenedor)).isEqualByComparingTo("25");
        assertThat(movimientos(id)).isEqualTo(1);

        var repetido = aprobar(SUPERVISOR, id, aprobado.datos().get("version").asLong());
        assertThat(repetido.estado()).isEqualTo(409);
        assertThat(repetido.error()).isEqualTo("INV-053");
        assertThat(stock(contenedor)).isEqualByComparingTo("25");
    }

    @Test
    void elAdministradorDelSistemaExentoApruebaSuPropioAjuste() throws Exception {
        configurar("SIEMPRE", null, null);
        long contenedor = recepcionar(709, "10", "1.00");
        var propio = ajustar(SUPERVISOR, contenedor, "8");
        long id = propio.datos().get("id").asLong();
        long version = propio.datos().get("version").asLong();
        assertThat(aprobar(SUPERVISOR, id, version).error()).isEqualTo("INV-048");

        String exento = "z".repeat(43);
        sesion(exento, 20, Set.of("inventario.ajuste.consultar", "inventario.ajuste.aprobar"), Alcance.TOTAL);
        var normal = accesos.consultar(exento).orElseThrow();
        when(accesos.consultar(exento))
                .thenReturn(Optional.of(com.exodia.sesion.prueba.SesionesDePrueba.exenta(normal)));
        var aprobado = aprobar(exento, id, version);
        assertThat(aprobado.estado()).isEqualTo(200);
        assertThat(aprobado.datos().get("notaAprobacion").asText())
                .isEqualTo("Aprobado por el administrador del sistema, sin segunda firma");
        assertThat(stock(contenedor)).isEqualByComparingTo("8");
    }

    @Test
    void rechazarConservaElMotivoYNoMueveStock() throws Exception {
        configurar("SIEMPRE", null, null);
        long contenedor = recepcionar(701, "10", "1.00");
        var pedido = ajustar(BODEGUERO, contenedor, "8");
        long id = pedido.datos().get("id").asLong();
        long version = pedido.datos().get("version").asLong();

        assertThat(rechazar(SUPERVISOR, id, version, " ").estado()).isEqualTo(400);
        var rechazado = rechazar(SUPERVISOR, id, version, "Hay que recontar");

        assertThat(rechazado.estado()).isEqualTo(200);
        assertThat(rechazado.datos().get("estado").asText()).isEqualTo("RECHAZADO");
        assertThat(rechazado.datos().get("motivoRechazo").asText()).isEqualTo("Hay que recontar");
        assertThat(aprobar(SUPERVISOR, id, rechazado.datos().get("version").asLong()).error()).isEqualTo("INV-053");
        assertThat(stock(contenedor)).isEqualByComparingTo("10");
        assertThat(movimientos(id)).isZero();
        assertThat(enviar(get("/api/v1/ajustes?estado=RECHAZADO"), SUPERVISOR).datos().get("contenido")).hasSize(1);
    }

    @Test
    void alAprobarSeConservaLoMovidoDespuesYSinStockSeRechazaLaAprobacion() throws Exception {
        configurar("SOBRE_UMBRAL", "5", null);
        long contenedor = recepcionar(702, "50", "1.00");
        var pedido = ajustar(BODEGUERO, contenedor, "30");
        long id = pedido.datos().get("id").asLong();
        long version = pedido.datos().get("version").asLong();

        ajustar(BODEGUERO, contenedor, "47");
        assertThat(aprobar(SUPERVISOR, id, version).estado()).isEqualTo(200);
        assertThat(stock(contenedor)).isEqualByComparingTo("27");

        var sinStock = ajustar(BODEGUERO, contenedor, "0");
        long sinStockId = sinStock.datos().get("id").asLong();
        configurar("NUNCA", null, null);
        ajustar(BODEGUERO, contenedor, "20");

        var respuesta = aprobar(SUPERVISOR, sinStockId, sinStock.datos().get("version").asLong());
        assertThat(respuesta.estado()).isEqualTo(409);
        assertThat(respuesta.error()).isEqualTo("INV-054");
        assertThat(stock(contenedor)).isEqualByComparingTo("20");
        assertThat(enviar(get("/api/v1/ajustes/" + sinStockId), SUPERVISOR).datos().get("estado").asText())
                .isEqualTo("PENDIENTE");
    }

    @Test
    void elUmbralPorValorCubreElCambioDePrecio() throws Exception {
        configurar("SOBRE_UMBRAL", null, "100");
        long contenedor = recepcionar(703, "50", "4.00");

        assertThat(ajustar(BODEGUERO, contenedor, "25").datos().get("estado").asText()).isEqualTo("APLICADO");
        var precio = enviar(post("/api/v1/ajustes").contentType(MediaType.APPLICATION_JSON).content("""
                {"bodegaId":%d,"tipoAjusteCodigo":"PRECIO","lineas":[{"contenedorId":%d,"precioNuevo":9.00}]}
                """.formatted(bodegaId, contenedor)), BODEGUERO);

        assertThat(precio.datos().get("estado").asText()).isEqualTo("PENDIENTE");
        var aprobado = aprobar(SUPERVISOR, precio.datos().get("id").asLong(), precio.datos().get("version").asLong());
        assertThat(aprobado.estado()).isEqualTo(200);
        assertThat(jdbc.queryForObject("SELECT precio_unitario FROM inv_contenedores WHERE id = ?",
                BigDecimal.class, contenedor)).isEqualByComparingTo("9");
    }

    @Test
    void dosAprobacionesALaVezMuevenElStockUnaSolaVez() throws Exception {
        configurar("SIEMPRE", null, null);
        long contenedor = recepcionar(704, "40", "1.00");
        var pedido = ajustar(BODEGUERO, contenedor, "10");
        long id = pedido.datos().get("id").asLong();
        long version = pedido.datos().get("version").asLong();

        var primera = CompletableFuture.supplyAsync(() -> intentar(SUPERVISOR, id, version));
        var segunda = CompletableFuture.supplyAsync(() -> intentar(OTRO_SUPERVISOR, id, version));

        assertThat(List.of(primera.join(), segunda.join())).containsExactlyInAnyOrder(200, 409);
        assertThat(stock(contenedor)).isEqualByComparingTo("10");
        assertThat(movimientos(id)).isEqualTo(1);
    }

    @Test
    void elAjusteDeOtraBodegaOEmpresaNoExiste() throws Exception {
        configurar("SIEMPRE", null, null);
        long contenedor = recepcionar(705, "10", "1.00");
        var pedido = ajustar(BODEGUERO, contenedor, "5");
        long id = pedido.datos().get("id").asLong();
        long version = pedido.datos().get("version").asLong();

        sesion(SUPERVISOR, 20, Set.of("inventario.ajuste.aprobar"),
                new Alcance(null, new Alcance.Dimension(Alcance.Dimension.Modo.LISTA, Set.of(999_999L)), null));
        assertThat(aprobar(SUPERVISOR, id, version).estado()).isEqualTo(404);

        var otra = empresas.save(Empresa.builder().codigo("AP-" + UUID.randomUUID().toString().substring(0, 8))
                .nombre("Ajena").build());
        empresa = otra;
        sesion(OTRO_SUPERVISOR, 30, Set.of("inventario.ajuste.aprobar"), Alcance.TOTAL);
        assertThat(aprobar(OTRO_SUPERVISOR, id, version).estado()).isEqualTo(404);
        assertThat(rechazar(OTRO_SUPERVISOR, id, version, "ajena").estado()).isEqualTo(404);
    }

    @Test
    void unContenedorDeOtraBodegaNoEntraEnElAjuste() throws Exception {
        configurar("SIEMPRE", null, null);
        long propio = recepcionar(706, "10", "1.00");
        long central = bodegaId;
        otraBodega();
        long ajeno = recepcionar(707, "10", "1.00");

        for (String linea : List.of("\"cantidadNueva\":5", "\"cantidadNueva\":15", "\"precioNuevo\":3")) {
            var respuesta = enviar(post("/api/v1/ajustes").contentType(MediaType.APPLICATION_JSON).content("""
                    {"bodegaId":%d,"tipoAjusteCodigo":"CANTIDAD","motivo":"Conteo",
                    "lineas":[{"contenedorId":%d,"cantidadNueva":8},{"contenedorId":%d,%s}]}
                    """.formatted(central, propio, ajeno, linea)), BODEGUERO);
            assertThat(respuesta.estado()).isEqualTo(422);
            assertThat(respuesta.error()).isEqualTo("INV-055");
        }

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM inv_ajustes WHERE empresa_id = ?",
                Integer.class, empresa.getId())).isZero();
        assertThat(eventos()).isEmpty();
        assertThat(stock(ajeno)).isEqualByComparingTo("10");
    }

    @Test
    void siElContenedorCambiaDeBodegaAntesDeAprobarNoSeAplica() throws Exception {
        configurar("SIEMPRE", null, null);
        long contenedor = recepcionar(708, "10", "1.00");
        var pedido = ajustar(BODEGUERO, contenedor, "5");
        long id = pedido.datos().get("id").asLong();
        long version = pedido.datos().get("version").asLong();

        otraBodega();
        jdbc.update("UPDATE inv_contenedores SET bodega_id = ?, ubicacion_id = ? WHERE id = ?",
                bodegaId, ubicacionId, contenedor);

        var respuesta = aprobar(SUPERVISOR, id, version);
        assertThat(respuesta.estado()).isEqualTo(409);
        assertThat(respuesta.error()).isEqualTo("INV-054");
        assertThat(stock(contenedor)).isEqualByComparingTo("10");
        assertThat(movimientos(id)).isZero();
        assertThat(rechazar(SUPERVISOR, id, version, "Trasladado").estado()).isEqualTo(200);
    }

    @Test
    void sobreUmbralExigeAlgunUmbral() throws Exception {
        var sin = configurar("SOBRE_UMBRAL", null, null);
        assertThat(sin.estado()).isEqualTo(400);

        var con = configurar("SOBRE_UMBRAL", "3", "10");
        assertThat(con.datos().get("ajusteUmbralUnidades").decimalValue()).isEqualByComparingTo("3");
        var sinValor = configurar("SOBRE_UMBRAL", "3", null);
        assertThat(sinValor.datos().hasNonNull("ajusteUmbralValor")).isFalse();
    }

    private void otraBodega() {
        var bodega = bodegas.save(Bodega.builder().empresa(empresa).codigo("B2").nombre("Bodega secundaria")
                .build());
        bodegaId = bodega.getId();
        ubicacionId = ubicaciones.save(Ubicacion.builder().bodega(bodega).codigo("U2").nombre("Ubicacion 2").build())
                .getId();
    }

    private void sesion(String token, long usuario, Set<String> acciones, Alcance alcance) {
        when(accesos.consultar(token)).thenReturn(Optional.of(com.exodia.sesion.prueba.SesionesDePrueba.conModulos(usuario, empresa.getId(), List.of(),
                Instant.now().plusSeconds(600), empresa.getCodigo(), empresa.getNombre(), false,
                acciones, alcance, null, null, null)));
    }

    private Response enviar(MockHttpServletRequestBuilder peticion, String token) throws Exception {
        var respuesta = mockMvc.perform(peticion.header("Authorization", "Bearer " + token))
                .andReturn().getResponse();
        String cuerpo = respuesta.getContentAsString();
        return new Response(respuesta.getStatus(), json.readTree(cuerpo.isEmpty() ? "{}" : cuerpo));
    }

    private Response configurar(String modo, String unidadesUmbral, String valor) throws Exception {
        return enviar(patch("/api/v1/configuracion-empresa").contentType(MediaType.APPLICATION_JSON).content("""
                {"ajusteAprobacion":"%s","ajusteUmbralUnidades":%s,"ajusteUmbralValor":%s}
                """.formatted(modo, unidadesUmbral, valor)), BODEGUERO);
    }

    private long recepcionar(long producto, String cantidad, String precio) throws Exception {
        var respuesta = enviar(post("/api/v1/recepciones").header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"bodegaId":%d,"tipoRecepcion":"MANUAL","lineas":[{"productoId":%d,"unidadId":%d,
                        "ubicacionId":%d,"cantidad":%s,"precioUnitario":%s}]}
                        """.formatted(bodegaId, producto, unidadId, ubicacionId, cantidad, precio)), BODEGUERO);
        assertThat(respuesta.estado()).isEqualTo(201);
        return respuesta.datos().get("lineas").get(0).get("contenedorId").asLong();
    }

    private Response ajustar(String token, long contenedor, String cantidadNueva) throws Exception {
        var respuesta = enviar(post("/api/v1/ajustes").contentType(MediaType.APPLICATION_JSON).content("""
                {"bodegaId":%d,"tipoAjusteCodigo":"CANTIDAD","motivo":"Conteo",
                "lineas":[{"contenedorId":%d,"cantidadNueva":%s}]}
                """.formatted(bodegaId, contenedor, cantidadNueva)), token);
        assertThat(respuesta.estado()).isEqualTo(201);
        return respuesta;
    }

    private Response aprobar(String token, long id, long version) throws Exception {
        return enviar(patch("/api/v1/ajustes/" + id + "/aprobar").contentType(MediaType.APPLICATION_JSON)
                .content("{\"version\":" + version + "}"), token);
    }

    private Response rechazar(String token, long id, long version, String motivo) throws Exception {
        return enviar(patch("/api/v1/ajustes/" + id + "/rechazar").contentType(MediaType.APPLICATION_JSON)
                .content("{\"version\":" + version + ",\"motivo\":\"" + motivo + "\"}"), token);
    }

    private int intentar(String token, long id, long version) {
        try {
            return aprobar(token, id, version).estado();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private BigDecimal stock(long contenedor) {
        return jdbc.queryForObject("""
                SELECT COALESCE(SUM(cantidad), 0) FROM inv_operaciones WHERE contenedor_id = ? AND activo
                """, BigDecimal.class, contenedor);
    }

    private int movimientos(long ajuste) {
        return jdbc.queryForObject("""
                SELECT COUNT(*) FROM inv_operaciones WHERE tipo_referencia = 'AJUSTE' AND referencia_id = ?
                """, Integer.class, ajuste);
    }

    private List<String> eventos() {
        return jdbc.queryForList("SELECT contenido FROM inv_outbox WHERE tipo = ?", String.class,
                        "inventario.ajuste.pendiente-aprobacion").stream()
                .filter(c -> c.replace(" ", "").contains("\"empresaId\":" + empresa.getId() + ","))
                .map(c -> c.replace(" ", "")).toList();
    }
}
