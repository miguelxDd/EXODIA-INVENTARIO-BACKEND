package com.exodia.inventario.integration;

import com.exodia.inventario.domain.enums.EstadoSucursal;
import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;
import com.exodia.inventario.domain.vo.Sucursal;
import com.exodia.inventario.repository.catalogo.BodegaRepository;
import com.exodia.inventario.repository.catalogo.UbicacionRepository;
import com.exodia.sesion.prueba.TokensDePrueba;
import com.exodia.sesion.servicio.FuenteClaves;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

@Tag("integration")
@AutoConfigureMockMvc
class FuentesInternasIntegrationTest extends EventosNotificacionesBase {

    private static final String COSTOS = "inventario.costo.consultar";
    private static final long PRODUCTO = 8902;
    private static final TokensDePrueba TOKENS = new TokensDePrueba();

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

    private final ObjectMapper lector = new ObjectMapper();
    private Escenario central;
    private Bodega segunda;
    private long empresa;

    private record Fuente(String ruta, String accion, String costo) {}

    @BeforeEach
    void preparar() {
        when(canalEstructura.sucursales(anyLong())).thenReturn(List.of(CASA_MATRIZ,
                new Sucursal(2L, "002", "Sucursal 02", true, EstadoSucursal.ACTIVA, 0)));
        central = escenario();
        empresa = central.empresa().getId();
        segunda = Bodega.builder().empresa(central.empresa()).codigo("B2").nombre("Bodega de la 02").build();
        segunda.setSucursalId(2L);
        segunda = bodegaRepository.save(segunda);
        var ubicacion = ubicacionRepository.save(
                Ubicacion.builder().bodega(segunda).codigo("U2").nombre("Ubicación 2").build());
        contenedor(central, PRODUCTO, null, "10");
        contenedor(new Escenario(central.empresa(), segunda, ubicacion, central.unidad()), PRODUCTO, null, "4");
    }

    private List<Fuente> fuentes() {
        String hoy = LocalDate.now(ZoneId.of("America/El_Salvador")).toString();
        return List.of(
                new Fuente("/interno/v1/fuentes-reporte/registro-control?desde=" + hoy + "&hasta=" + hoy,
                        "inventario.fuente_reporte.consultar", "costoUnitario"),
                new Fuente("/interno/v1/fuentes-reporte/inventario-fisico?fechaCorte=" + hoy,
                        "inventario.fuente_reporte.consultar", "costoUnitario"),
                new Fuente("/interno/v1/existencias/corte?fecha=" + hoy, "inventario.stock.consultar", "costoUnitario"),
                new Fuente("/interno/v1/reportes/auxiliar-inventario?productoId=" + PRODUCTO,
                        "inventario.reporte.consultar", "costoPromedio"),
                new Fuente("/interno/v1/reportes/valorizacion-actual/paginada?page=0", COSTOS, "costoUnitario"),
                new Fuente("/interno/v1/kardex?page=0&size=50", "inventario.kardex.consultar", null),
                new Fuente("/interno/v1/stock/consolidado?page=0&size=50", "inventario.stock.consultar", null),
                new Fuente("/interno/v1/bodegas", "inventario.bodega.consultar", null),
                new Fuente("/interno/v1/maximos-minimos?bodegaId=" + central.bodega().getId(),
                        "inventario.parametro.consultar", null),
                new Fuente("/interno/v1/ubicaciones?bodegaId=" + central.bodega().getId(),
                        "inventario.ubicacion.consultar", null),
                new Fuente("/interno/v1/unidades", "inventario.unidad.consultar", null));
    }

    @Test
    void cadaFuenteExigeSuAccionYUnUsuario() throws Exception {
        for (Fuente fuente : fuentes()) {
            var respuesta = pedir(fuente.ruta(), delegado(null, fuente.accion()));
            if (fuente.accion().equals(COSTOS)) {
                assertEquals(200, respuesta.estado(), fuente.ruta() + " " + respuesta.cuerpo());
            } else if (fuente.costo() != null) {
                assertEquals(200, respuesta.estado(), fuente.ruta() + " " + respuesta.cuerpo());
                assertTrue(!respuesta.cuerpo().contains("\"" + fuente.costo() + "\""),
                        fuente.ruta() + " " + respuesta.cuerpo());
                respuesta = pedir(fuente.ruta(), delegado(null, fuente.accion(), COSTOS));
            }
            assertEquals(200, respuesta.estado(), fuente.ruta() + " " + respuesta.cuerpo());
            if (fuente.costo() != null) assertTrue(respuesta.cuerpo().contains("\"" + fuente.costo() + "\""),
                    fuente.ruta() + " " + respuesta.cuerpo());

            assertEquals(403, pedir(fuente.ruta(), delegado(null, "inventario.lote.consultar")).estado(), fuente.ruta());
            assertEquals(401, pedir(fuente.ruta(), "s".repeat(43)).estado(), fuente.ruta());
            if (!fuente.ruta().endsWith("/unidades")) {
                String sinUsuario = TOKENS.firmar(TokensDePrueba.claims("reportes", "inventario", fuente.accion())
                        .claim("emp", empresa).build());
                assertEquals(403, pedir(fuente.ruta(), sinUsuario).estado(), fuente.ruta());
            }
        }
    }

    @Test
    void elAlcanceDelUsuarioSeAplicaAntesDeSumar() throws Exception {
        for (Fuente fuente : fuentes()) {
            if (fuente.accion().equals("inventario.unidad.consultar") || fuente.ruta().contains("/ubicaciones")
                    || fuente.ruta().contains("/maximos-minimos")) {
                continue;
            }
            String token = delegado(List.of(segunda.getId()), fuente.accion());
            var respuesta = pedir(fuente.ruta(), token);
            assertEquals(200, respuesta.estado(), fuente.ruta() + " " + respuesta.cuerpo());
            var datos = lector.readTree(respuesta.cuerpo()).get("datos");
            datos.findValues("bodegaId").stream().filter(n -> !n.isNull())
                    .forEach(n -> assertEquals(segunda.getId(), n.asLong(), fuente.ruta() + " " + datos));
            if (fuente.ruta().contains("corte?fecha") || fuente.ruta().contains("inventario-fisico")) {
                assertEquals(4, datos.get("contenido").get(0).get("cantidad").asInt(), fuente.ruta());
            }
        }
        var bodegas = lector.readTree(pedir("/interno/v1/bodegas",
                delegado(List.of(segunda.getId()), "inventario.bodega.consultar")).cuerpo()).get("datos");
        assertEquals(1, bodegas.size(), bodegas.toString());
        assertEquals(2, bodegas.get(0).at("/sucursal/id").asInt(), bodegas.toString());

        var fuera = pedir("/interno/v1/ubicaciones?bodegaId=" + central.bodega().getId(),
                delegado(List.of(segunda.getId()), "inventario.ubicacion.consultar"));
        assertEquals(404, fuera.estado(), fuera.cuerpo());
        assertTrue(fuera.cuerpo().contains("ACC-105"), fuera.cuerpo());

        assertEquals(404, pedir("/interno/v1/maximos-minimos?bodegaId=" + central.bodega().getId(),
                delegado(List.of(segunda.getId()), "inventario.parametro.consultar")).estado());
    }

    @Test
    void kardexYConsolidadoSoloLlevanCostosSiElTokenLosPide() throws Exception {
        for (String[] caso : new String[][]{
                {"/interno/v1/kardex", "inventario.kardex.consultar", "precioUnitario"},
                {"/interno/v1/stock/consolidado", "inventario.stock.consultar", "precioUnitario"}}) {
            var sin = pedir(caso[0], delegado(null, caso[1]));
            assertTrue(!sin.cuerpo().contains(caso[2]), sin.cuerpo());
            var con = pedir(caso[0], delegado(null, caso[1], COSTOS));
            assertTrue(con.cuerpo().contains(caso[2]), con.cuerpo());
        }
    }

    @Test
    void elTokenDeOtraEmpresaNoVeNada() throws Exception {
        Escenario otra = escenario();
        empresa = otra.empresa().getId();
        var consolidado = pedir("/interno/v1/stock/consolidado", delegado(null, "inventario.stock.consultar"));
        assertEquals(0, lector.readTree(consolidado.cuerpo()).at("/datos/contenido").size(), consolidado.cuerpo());
        var ubicaciones = pedir("/interno/v1/ubicaciones?bodegaId=" + central.bodega().getId(),
                delegado(null, "inventario.ubicacion.consultar"));
        assertEquals(404, ubicaciones.estado(), ubicaciones.cuerpo());
    }

    private String delegado(List<Long> bodegas, String... acciones) {
        var claims = TokensDePrueba.claims("reportes", "inventario", acciones).claim("emp", empresa)
                .claim("usr", 31L).claim("ses", UUID.randomUUID().toString());
        if (bodegas != null) claims.claim("alc", Map.of("s", "*", "b", new ArrayList<>(bodegas), "p", "*"));
        return TOKENS.firmar(claims.build());
    }

    private record Response(int estado, String cuerpo) {}

    private Response pedir(String ruta, String token) throws Exception {
        var respuesta = mvc.perform(get(ruta).header("Authorization", "Bearer " + token)).andReturn().getResponse();
        return new Response(respuesta.getStatus(), respuesta.getContentAsString(StandardCharsets.UTF_8));
    }
}
