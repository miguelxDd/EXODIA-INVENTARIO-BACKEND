package com.exodia.inventario.integration;

import com.exodia.sesion.prueba.TokensDePrueba;
import com.exodia.sesion.servicio.FuenteClaves;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Tag("integration")
@AutoConfigureMockMvc
class VentaAjustePermisosIntegrationTest extends BaseIntegrationTest {
    private static final String VENTAS = "v".repeat(43);
    private static final String FACTURACION = "f".repeat(43);
    private static final String INVENTARIO = "i".repeat(43);
    private static final String RUTA = "/api/v1/ventas-ajustes";

    private static final TokensDePrueba TOKENS = new TokensDePrueba();

    @TestConfiguration
    static class Claves {
        @Bean
        @Primary
        FuenteClaves claves() {
            return TOKENS.claves();
        }
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private org.springframework.jdbc.core.JdbcTemplate jdbc;

    @BeforeEach
    void sesiones() {
        autenticarComo(VENTAS, 1L, "ventas");
        autenticarComo(FACTURACION, 1L, "facturacion");
        autenticarComo(INVENTARIO, 1L, "inventario");
    }

    private org.springframework.test.web.servlet.ResultActions crear(String token) throws Exception {
        return mockMvc.perform(post(RUTA).header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content("{}"));
    }

    private static void autorizado(org.springframework.test.web.servlet.ResultActions r) throws Exception {
        int estado = r.andReturn().getResponse().getStatus();
        org.junit.jupiter.api.Assertions.assertTrue(estado != 401 && estado != 403, "estado " + estado);
    }

    @Test
    void soloInventarioCreaElAjusteConSuSesion() throws Exception {
        autorizado(crear(INVENTARIO));
        crear(VENTAS).andExpect(status().isForbidden());
        crear(FACTURACION).andExpect(status().isForbidden());
        mockMvc.perform(post(RUTA).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void ventasSinElModuloNoUsaLasRutasPublicasYSuServicioSiLasInternas() throws Exception {
        jdbc.update("INSERT INTO inv_empresas (id, codigo, nombre) VALUES (7110, 'COB-7110', 'Empresa COB-7110') "
                + "ON CONFLICT DO NOTHING");
        jdbc.update("INSERT INTO inv_bodegas (empresa_id, codigo, nombre) VALUES (7110, 'B-PERM', 'Permisos') "
                + "ON CONFLICT DO NOTHING");
        jdbc.update("INSERT INTO inv_unidades (empresa_id, codigo, nombre, abreviatura) "
                + "VALUES (7110, 'U-PERM', 'Permisos', 'UP') ON CONFLICT DO NOTHING");
        long bodega = jdbc.queryForObject(
                "SELECT id FROM inv_bodegas WHERE empresa_id = 7110 AND codigo = 'B-PERM'", Long.class);
        long unidad = jdbc.queryForObject(
                "SELECT id FROM inv_unidades WHERE empresa_id = 7110 AND codigo = 'U-PERM'", Long.class);
        autenticarConEmpresa(VENTAS, 7110L, "COB-7110", "ventas");
        autenticarConEmpresa(FACTURACION, 7110L, "COB-7110", "facturacion");
        var lecturas = java.util.List.of(
                new Lectura("/inventario/stock/disponible-fefo?productoId=1&bodegaId=" + bodega,
                        "/stock/disponible-fefo?productoId=1&bodegaId=" + bodega, "inventario.disponibilidad.consultar", 200),
                new Lectura("/unidades/" + unidad, "/unidades/" + unidad, "inventario.disponibilidad.consultar", 200),
                new Lectura("/bodegas/" + bodega, "/bodegas/" + bodega, "inventario.disponibilidad.consultar", 200),
                new Lectura("/ventas-ajustes/salidas/987654", "/ventas-ajustes/salidas/987654",
                        "inventario.salida_venta.consultar", 404));

        for (var lectura : lecturas) {
            for (String sesion : new String[]{VENTAS, FACTURACION}) {
                mockMvc.perform(get("/api/v1" + lectura.publica()).header("Authorization", "Bearer " + sesion))
                        .andExpect(status().isForbidden());
            }
            String interna = "/interno/v1" + lectura.interna();
            mockMvc.perform(get(interna).header("Authorization", servicio("inventario", 7110, lectura.accion())))
                    .andExpect(status().is(lectura.estado()));
            mockMvc.perform(get(interna).header("Authorization", "Bearer " + INVENTARIO))
                    .andExpect(status().isUnauthorized());
            mockMvc.perform(get(interna).header("Authorization", servicio("facturacion", 7110, lectura.accion())))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get(interna).header("Authorization",
                            servicio("inventario", 7110, "inventario.registro_control.adjuntar")))
                    .andExpect(status().isForbidden());
        }
        for (String ruta : new String[]{"/interno/v1/ventas-ajustes", "/interno/v1/registro-control/documentos"}) {
            String accion = ruta.endsWith("documentos") ? "inventario.registro_control.adjuntar"
                    : "inventario.salida_venta.registrar";
            autorizado(mockMvc.perform(post(ruta).header("Authorization", servicio("inventario", 7110, accion))
                    .contentType(MediaType.APPLICATION_JSON).content("{}")));
            mockMvc.perform(post(ruta).header("Authorization", "Bearer " + VENTAS)
                    .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized());
        }
        String reservas = "/interno/v1/reservas/ventas/987654";
        mockMvc.perform(get(reservas).header("Authorization",
                        servicio("inventario", 7110, "inventario.reserva_venta.gestionar")))
                .andExpect(status().isOk());
        mockMvc.perform(get(reservas).header("Authorization",
                        servicio("inventario", 7110, "inventario.salida_venta.registrar")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get(reservas).header("Authorization", "Bearer " + VENTAS)).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/interno/v1/bodegas/" + bodega)
                        .header("Authorization", servicio("inventario", 999_999, "inventario.disponibilidad.consultar")))
                .andExpect(status().isNotFound());
    }

    private record Lectura(String publica, String interna, String accion, int estado) {}

    private static String servicio(String audiencia, long empresa, String accion) {
        return "Bearer " + TOKENS.delegado("ventas", audiencia, empresa, 31, accion);
    }
}
