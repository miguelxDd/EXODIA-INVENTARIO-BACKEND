package com.exodia.inventario.integration;

import com.exodia.inventario.domain.enums.EstadoSucursal;
import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.vo.Sucursal;
import com.exodia.inventario.repository.catalogo.BodegaRepository;
import com.exodia.inventario.repository.catalogo.UbicacionRepository;
import com.exodia.sesion.Sesion;
import com.exodia.sesion.autorizacion.Alcance;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Tag("integration")
@AutoConfigureMockMvc
class AlcanceBodegasIntegrationTest extends EventosNotificacionesBase {

    private static final Sucursal SEGUNDA = new Sucursal(2L, "002", "Sucursal 02", true, EstadoSucursal.ACTIVA, 0);
    private static final long PRODUCTO = 8801;

    @Autowired private MockMvc mvc;
    @Autowired private BodegaRepository bodegaRepository;
    @Autowired private UbicacionRepository ubicacionRepository;
    @Autowired @Qualifier("requestMappingHandlerMapping") private RequestMappingHandlerMapping rutas;

    private final ObjectMapper lector = new ObjectMapper();

    private Escenario central;
    private Escenario segunda;
    private Contenedor enCentral;
    private Contenedor enSegunda;
    private long empresa;
    private String codigoEmpresa;

    @BeforeEach
    void preparar() {
        when(canalEstructura.sucursales(org.mockito.ArgumentMatchers.anyLong()))
                .thenReturn(List.of(CASA_MATRIZ, SEGUNDA));
        central = escenario();
        empresa = central.empresa().getId();
        codigoEmpresa = central.empresa().getCodigo();
        Bodega bodega = Bodega.builder().empresa(central.empresa()).codigo("B2").nombre("Bodega de la 02").build();
        bodega.setSucursalId(2L);
        bodega = bodegaRepository.save(bodega);
        Ubicacion ubicacion = ubicacionRepository.save(
                Ubicacion.builder().bodega(bodega).codigo("U2").nombre("Ubicación 2").build());
        segunda = new Escenario(central.empresa(), bodega, ubicacion, central.unidad());
        enCentral = contenedor(central, PRODUCTO, lote(central, PRODUCTO, "L-CENTRAL", LocalDate.now().plusDays(9)),
                "10");
        enSegunda = contenedor(segunda, PRODUCTO, lote(segunda, PRODUCTO, "L-SEGUNDA", LocalDate.now().plusDays(9)),
                "4");
    }

    @Test
    void quienSoloTieneLaSucursal02NoVeNadaDeLaCasaMatriz() throws Exception {
        limitadoALaSegunda();

        assertEquals(List.of("B2"), textos(datos("/api/v1/bodegas"), "codigo"));
        assertEquals(List.of("B2"), textos(datos("/api/v1/inventario/bodegas/opciones"), "codigo"));
        assertEquals(List.of("B1", "B2"),
                textos(datos("/api/v1/inventario/bodegas/opciones?destinoTraslado=true"), "codigo"));
        assertEquals(Set.of(segunda.bodega().getId()), bodegasDe("/api/v1/inventario/stock/consolidado"));
        assertEquals(Set.of(segunda.bodega().getId()), bodegasDe("/api/v1/inventario/kardex"));
        assertEquals(Set.of(segunda.bodega().getId()), bodegasDe("/api/v1/inventario/stock/agrupado"));
        String lotes = datos("/api/v1/lotes/buscar").toString();
        assertEquals(true, lotes.contains("L-SEGUNDA"), lotes);
        assertEquals(false, lotes.contains("L-CENTRAL"), lotes);
        String porProducto = datos("/api/v1/lotes/por-producto/" + PRODUCTO).toString();
        assertEquals(false, porProducto.contains("L-CENTRAL"), porProducto);
        assertEquals(List.of("Bodega de la 02"), textos(datos("/api/v1/inventario/stock/por-lote?productoId=" + PRODUCTO)
                .findValue("contenido"), "bodegaNombre").stream().distinct().toList(), "por-lote");

        for (String ruta : List.of(
                "/api/v1/bodegas/" + central.bodega().getId(),
                "/api/v1/ubicaciones/" + central.ubicacion().getId(),
                "/api/v1/ubicaciones?bodegaId=" + central.bodega().getId(),
                "/api/v1/inventario/stock/contenedor/" + enCentral.getId(),
                "/api/v1/inventario/stock/barcode/" + enCentral.getCodigoBarras(),
                "/api/v1/inventario/stock/consolidado?bodegaId=" + central.bodega().getId(),
                "/api/v1/inventario/kardex?contenedorId=" + enCentral.getId(),
                "/api/v1/lotes/" + enCentral.getLote().getId(),
                "/api/v1/lotes/" + enCentral.getLote().getId() + "/trazabilidad",
                "/api/v1/lecturas/" + enCentral.getCodigoBarras(),
                "/api/v1/etiquetas/contenedores/" + enCentral.getId(),
                "/api/v1/etiquetas/bodegas/" + central.bodega().getId(),
                "/api/v1/existencias/alcance?tipo=BODEGA&id=" + central.bodega().getId())) {
            enviar(get(ruta)).andExpect(status().isNotFound()).andExpect(jsonPath("$.codigoError").value("ACC-105"));
        }
        enviar(get("/api/v1/lecturas/" + enSegunda.getCodigoBarras())).andExpect(status().isOk());

        fuera(post("/api/v1/mermas").content("{\"contenedorId\":" + enCentral.getId()
                + ",\"cantidad\":1,\"motivo\":\"rota\"}"));
        fuera(post("/api/v1/ajustes").content(ajuste(central.bodega().getId(), enCentral.getId())));
        // La bodega declarada es propia, pero el contenedor no.
        fuera(post("/api/v1/ajustes").content(ajuste(segunda.bodega().getId(), enCentral.getId())));
        fuera(post("/api/v1/conteos").content("{\"bodegaId\":" + central.bodega().getId() + "}"));
        enviar(get("/api/v1/conciliacion")).andExpect(status().isNotFound());
    }

    @Test
    void unTrasladoSoloSeDespachaYSeRecibeDesdeElLadoPermitido() throws Exception {
        sesion(Alcance.TOTAL, null);
        long traslado = id(enviar(post("/api/v1/transferencias").content("{\"bodegaOrigenId\":"
                + central.bodega().getId() + ",\"bodegaDestinoId\":" + segunda.bodega().getId()
                + ",\"tipoTransferencia\":\"POR_PRODUCTO\",\"lineas\":[{\"productoId\":" + PRODUCTO + ",\"unidadId\":"
                + central.unidad().getId() + ",\"cantidadSolicitada\":3}]}")).andExpect(status().isCreated()));
        String base = "/api/v1/transferencias/" + traslado;
        enviar(patch(base + "/confirmar")).andExpect(status().isOk());

        limitadoALaSegunda();
        enviar(get(base)).andExpect(status().isOk());
        fuera(patch(base + "/despachar"));

        limitadoALaBodega(central.bodega().getId());
        enviar(patch(base + "/despachar")).andExpect(status().isOk());
        String recepcion = "{\"ubicacionDestinoId\":" + segunda.ubicacion().getId()
                + ",\"contenedores\":[{\"contenedorId\":" + enCentral.getId() + "}]}";
        fuera(patch(base + "/recibir").content(recepcion));

        limitadoALaSegunda();
        var contenedor = datos(base).findValues("contenedorId").getLast().asLong();
        enviar(patch(base + "/recibir").content("{\"ubicacionDestinoId\":" + segunda.ubicacion().getId()
                + ",\"contenedores\":[{\"contenedorId\":" + contenedor + "}]}")).andExpect(status().isOk());
    }

    @Test
    void conAlcanceLimitadoNoSeCreaUnaBodegaFueraDeEl() throws Exception {
        limitadoALaSegunda();
        // Sin sucursal se tomaría la casa matriz, que está fuera de su alcance.
        fuera(post("/api/v1/bodegas").content("{\"codigo\":\"N1\",\"nombre\":\"Nueva\"}"));
        fuera(post("/api/v1/bodegas").content("{\"codigo\":\"N1\",\"nombre\":\"Nueva\",\"sucursalId\":1}"));
        limitadoALaBodega(segunda.bodega().getId());
        fuera(post("/api/v1/bodegas").content("{\"codigo\":\"N1\",\"nombre\":\"Nueva\",\"sucursalId\":2}"));
        sesion(Alcance.TOTAL, 2L);
        fuera(post("/api/v1/bodegas").content("{\"codigo\":\"N1\",\"nombre\":\"Nueva\"}"));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM inv_bodegas WHERE empresa_id = ? AND codigo = 'N1'",
                Integer.class, empresa));
    }

    @Test
    void laSucursalActivaAcotaYSinEllaSeVeTodo() throws Exception {
        sesion(Alcance.TOTAL, 2L);
        assertEquals(List.of("B2"), textos(datos("/api/v1/bodegas"), "codigo"));
        assertEquals(Set.of(segunda.bodega().getId()), bodegasDe("/api/v1/inventario/stock/consolidado"));
        fuera(get("/api/v1/bodegas/" + central.bodega().getId()));

        sesion(Alcance.TOTAL, 1L);
        assertEquals(List.of("B1"), textos(datos("/api/v1/bodegas"), "codigo"));

        sesion(Alcance.TOTAL, null);
        assertEquals(List.of("B1", "B2"), textos(datos("/api/v1/bodegas"), "codigo"));
        assertEquals(Set.of(central.bodega().getId(), segunda.bodega().getId()),
                bodegasDe("/api/v1/inventario/stock/consolidado"));
        assertEquals(Set.of(central.bodega().getId(), segunda.bodega().getId()),
                bodegasDe("/api/v1/inventario/kardex"));
        enviar(get("/api/v1/bodegas/" + central.bodega().getId())).andExpect(status().isOk());
        enviar(get("/api/v1/conciliacion")).andExpect(status().isOk());
    }

    @Test
    void elEditorDeAlcanceVeTodasLasBodegasAunqueHayaSucursalActiva() throws Exception {
        sesion(Alcance.TOTAL, 2L);
        assertEquals(List.of("B2"), textos(datos("/api/v1/inventario/bodegas/opciones"), "codigo"));
        assertEquals(List.of("B1", "B2"),
                textos(datos("/api/v1/inventario/bodegas/opciones?paraAlcance=true"), "codigo"));

        limitadoALaSegunda();
        fuera(get("/api/v1/inventario/bodegas/opciones?paraAlcance=true"));
    }

    @Test
    void lasFuentesDeReporteDejanSoloLaSucursalPedidaAntesDeSumar() throws Exception {
        sesion(Alcance.TOTAL, null);
        String hoy = LocalDate.now(java.time.ZoneId.of("America/El_Salvador")).toString();

        for (long[] caso : new long[][]{{1, 10}, {2, 4}}) {
            String suc = "sucursalId=" + caso[0];
            assertEquals(caso[1], suma(datos("/api/v1/existencias/corte?fecha=" + hoy + "&" + suc), "cantidad"), suc);
            assertEquals(caso[1], suma(datos("/api/v1/fuentes-reporte/inventario-fisico?fechaCorte=" + hoy + "&" + suc),
                    "cantidad"), suc);
            assertEquals(caso[1], suma(datos("/api/v1/reportes/valorizacion-actual/paginada?" + suc),
                    "cantidadStock"), suc);
            assertEquals(caso[1], suma(datos("/api/v1/fuentes-reporte/registro-control?desde=" + hoy + "&hasta=" + hoy
                    + "&" + suc), "entradaUnidades"), suc);
            assertEquals(caso[1], datos("/api/v1/reportes/auxiliar-inventario?productoId=" + PRODUCTO + "&" + suc)
                    .get("saldoFinalCantidad").asInt(), suc);
            Long bodega = caso[0] == 1 ? central.bodega().getId() : segunda.bodega().getId();
            assertEquals(Set.of(bodega), bodegasDe("/api/v1/inventario/kardex?" + suc), suc);
            assertEquals(Set.of(bodega), bodegasDe("/api/v1/inventario/stock/consolidado?" + suc), suc);
        }
        assertEquals(14, suma(datos("/api/v1/existencias/corte?fecha=" + hoy), "cantidad"));
        // Una bodega de otra sucursal que la pedida no aporta nada.
        assertEquals(0, suma(datos("/api/v1/existencias/corte?fecha=" + hoy + "&sucursalId=2&bodegaId="
                + central.bodega().getId()), "cantidad"));

        limitadoALaSegunda();
        assertEquals(4, suma(datos("/api/v1/existencias/corte?fecha=" + hoy), "cantidad"));
        for (String ruta : List.of("/api/v1/existencias/corte?fecha=" + hoy + "&",
                "/api/v1/fuentes-reporte/inventario-fisico?fechaCorte=" + hoy + "&",
                "/api/v1/fuentes-reporte/registro-control?desde=" + hoy + "&hasta=" + hoy + "&",
                "/api/v1/reportes/auxiliar-inventario?productoId=" + PRODUCTO + "&",
                "/api/v1/reportes/valorizacion-actual/paginada?", "/api/v1/inventario/kardex?",
                "/api/v1/inventario/stock/consolidado?")) {
            fuera(get(ruta + "sucursalId=1"));
        }
    }

    private int suma(JsonNode datos, String campo) {
        var total = java.math.BigDecimal.ZERO;
        for (JsonNode fila : datos.get("contenido")) total = total.add(fila.get(campo).decimalValue());
        return total.intValueExact();
    }

    @Test
    void cadaEmpresaSoloAlcanzaSusBodegas() throws Exception {
        Escenario otra = escenario();
        Contenedor ajeno = contenedor(otra, PRODUCTO, null, "7");

        limitadoALaBodega(segunda.bodega().getId());
        enviar(get("/api/v1/bodegas/" + otra.bodega().getId())).andExpect(status().isNotFound());
        enviar(get("/api/v1/inventario/stock/contenedor/" + ajeno.getId())).andExpect(status().isNotFound());
        // Una lista de bodegas de otra empresa no concede nada.
        limitadoALaBodega(otra.bodega().getId());
        assertEquals(0, datos("/api/v1/bodegas").size());
        assertEquals(Set.of(), bodegasDe("/api/v1/inventario/stock/consolidado"));

        empresa = otra.empresa().getId();
        codigoEmpresa = otra.empresa().getCodigo();
        sesion(Alcance.TOTAL, null);
        assertEquals(List.of("B1"), textos(datos("/api/v1/bodegas"), "codigo"));
        assertEquals(Set.of(otra.bodega().getId()), bodegasDe("/api/v1/inventario/stock/consolidado"));
    }

    @Test
    void todasLasRutasDeLaApiEstanEnLaTablaDeAlcance() throws Exception {
        String tabla = Files.readString(Path.of("docs/alcance_bodegas.md"), StandardCharsets.UTF_8);
        var faltan = new TreeSet<String>();
        rutas.getHandlerMethods().forEach((info, metodo) -> {
            for (String patron : info.getPatternValues()) {
                if (!patron.startsWith("/api/v1/") && !patron.startsWith("/interno/v1/")) continue;
                info.getMethodsCondition().getMethods().forEach(verbo -> {
                    String fila = "| " + verbo + " | `" + patron.replace("|", "\\|") + "` |";
                    if (!tabla.contains(fila)) faltan.add(fila);
                });
            }
        });
        assertEquals(Set.of(), faltan);
    }

    private void limitadoALaSegunda() {
        sesion(new Alcance(new Alcance.Dimension(Alcance.Dimension.Modo.LISTA, Set.of(2L)), null, null), null);
    }

    private void limitadoALaBodega(long bodega) {
        sesion(new Alcance(null, new Alcance.Dimension(Alcance.Dimension.Modo.LISTA, Set.of(bodega)), null), null);
    }

    private void sesion(Alcance alcance, Long sucursalActiva) {
        when(accesos.consultar("s".repeat(43))).thenReturn(java.util.Optional.of(com.exodia.sesion.prueba.SesionesDePrueba.conModulos(1L, empresa,
                List.of("inventario"), Instant.now().plusSeconds(600), codigoEmpresa, "Eventos", false, null, alcance, sucursalActiva, null, null)));
    }

    private static String ajuste(long bodega, long contenedor) {
        return "{\"bodegaId\":" + bodega + ",\"tipoAjusteCodigo\":\"CANTIDAD\",\"motivo\":\"prueba\","
                + "\"lineas\":[{\"contenedorId\":" + contenedor + ",\"cantidadNueva\":1}]}";
    }

    private ResultActions enviar(MockHttpServletRequestBuilder peticion) throws Exception {
        return mvc.perform(peticion.header("Authorization", AUTORIZACION).contentType(MediaType.APPLICATION_JSON));
    }

    private void fuera(MockHttpServletRequestBuilder peticion) throws Exception {
        enviar(peticion).andExpect(status().isNotFound()).andExpect(jsonPath("$.codigoError").value("ACC-105"));
    }

    private JsonNode datos(String ruta) throws Exception {
        var respuesta = enviar(get(ruta)).andReturn().getResponse();
        assertEquals(200, respuesta.getStatus(), ruta + " " + respuesta.getContentAsString(StandardCharsets.UTF_8));
        return lector.readTree(respuesta.getContentAsString(StandardCharsets.UTF_8)).get("datos");
    }

    private long id(ResultActions respuesta) throws Exception {
        return lector.readTree(respuesta.andReturn().getResponse().getContentAsString()).get("datos").get("id").asLong();
    }

    private Set<Long> bodegasDe(String ruta) throws Exception {
        var ids = new java.util.HashSet<Long>();
        datos(ruta).findValues("bodegaId").forEach(n -> ids.add(n.asLong()));
        return ids;
    }

    private static List<String> textos(JsonNode lista, String campo) {
        var textos = new ArrayList<String>();
        lista.forEach(n -> textos.add(n.path(campo).asText()));
        return textos.stream().sorted().toList();
    }
}
