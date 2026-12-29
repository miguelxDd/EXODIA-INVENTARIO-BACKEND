package com.exodia.inventario.integration;

import com.exodia.inventario.domain.enums.EstadoSucursal;
import com.exodia.inventario.domain.enums.TipoOperacionCodigo;
import com.exodia.inventario.domain.vo.Sucursal;
import com.exodia.inventario.infraestructura.listener.SucursalEventListener;
import com.exodia.mensajeria.EventoIntegracion;
import com.exodia.sesion.cliente.FalloRemoto;
import com.exodia.sesion.prueba.TokensDePrueba;
import com.exodia.sesion.servicio.FuenteClaves;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Tag("integration")
@AutoConfigureMockMvc
class SucursalBodegaIntegrationTest extends EventosNotificacionesBase {

    private static final TokensDePrueba TOKENS = new TokensDePrueba();
    private static final String ACCION = "inventario.sucursal.consultar_uso";

    private static final Sucursal SEGUNDA = sucursal(2, "Sucursal 02", EstadoSucursal.ACTIVA, 0);

    @TestConfiguration
    static class Claves {
        @Bean
        @Primary
        FuenteClaves claves() {
            return TOKENS.claves();
        }
    }

    @Autowired private MockMvc mvc;
    @Autowired private SucursalEventListener consumidor;

    private Escenario e;
    private long empresa;

    @BeforeEach
    void preparar() {
        e = escenario();
        empresa = e.empresa().getId();
        autenticarEmpresa(empresa);
        canalCon(CASA_MATRIZ, SEGUNDA);
    }

    @Test
    void sinIndicarSucursalSeUsaLaCasaMatrizYLasBodegasAnterioresQuedanSinAsignar() throws Exception {
        crear("NUEVA", null).andExpect(status().isCreated())
                .andExpect(jsonPath("$.datos.sucursal.id").value(1))
                .andExpect(jsonPath("$.datos.sucursal.nombre").value("Casa matriz"))
                .andExpect(jsonPath("$.datos.sucursal.asignada").value(true));

        enviar(get("/api/v1/bodegas/" + e.bodega().getId())).andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.sucursal.id").value(1))
                .andExpect(jsonPath("$.datos.sucursal.asignada").value(false));
    }

    @Test
    void elFiltroDeLaCasaMatrizIncluyeLasSinAsignar() throws Exception {
        crear("B-2", 2L).andExpect(status().isCreated()).andExpect(jsonPath("$.datos.sucursal.id").value(2));

        enviar(get("/api/v1/bodegas?sucursalId=1")).andExpect(jsonPath("$.datos.length()").value(1))
                .andExpect(jsonPath("$.datos[0].codigo").value("B1"));
        enviar(get("/api/v1/bodegas?sucursalId=2")).andExpect(jsonPath("$.datos.length()").value(1))
                .andExpect(jsonPath("$.datos[0].codigo").value("B-2"));
        enviar(get("/api/v1/bodegas")).andExpect(jsonPath("$.datos.length()").value(2));
    }

    @Test
    void noSeAsignaUnaSucursalInactivaNiAjena() throws Exception {
        canalCon(CASA_MATRIZ, sucursal(3, "Cerrada", EstadoSucursal.INACTIVA, 1),
                sucursal(4, "Cerrando", EstadoSucursal.DESACTIVANDO, 1));
        for (long id : new long[]{3, 4, 99}) {
            crear("X-" + id, id).andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.codigoError").value("INV-SUC-001"));
            asignar(id).andExpect(status().isUnprocessableContent());
        }
    }

    @Test
    void laPrimeraAsignacionEsLibreYElCambioExigeLaBodegaVacia() throws Exception {
        var contenedor = contenedor(e, 7301, null, "4");

        asignar(2).andExpect(status().isOk()).andExpect(jsonPath("$.datos.sucursal.asignada").value(true));
        asignar(2).andExpect(status().isOk());
        asignar(1).andExpect(status().isConflict()).andExpect(jsonPath("$.codigoError").value("INV-SUC-002"))
                .andExpect(jsonPath("$.mensaje").value(org.hamcrest.Matchers.containsString("traslado")));

        mover(contenedor, TipoOperacionCodigo.AJUSTE_NEGATIVO, "4");
        jdbc.update("""
                INSERT INTO inv_reservas (empresa_id, contenedor_id, codigo_barras, producto_id, bodega_id,
                        cantidad_reservada, cantidad_cumplida, estado, tipo_referencia, referencia_id)
                VALUES (?, ?, ?, 7301, ?, 1, 0, 'PENDIENTE', 'PICKING', 1)
                """, empresa, contenedor.getId(), contenedor.getCodigoBarras(), e.bodega().getId());
        asignar(1).andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").value(org.hamcrest.Matchers.containsString("1 reserva abierta")));

        jdbc.update("UPDATE inv_reservas SET estado = 'CANCELADA' WHERE empresa_id = ?", empresa);
        asignar(1).andExpect(status().isOk()).andExpect(jsonPath("$.datos.sucursal.id").value(1));
        assertEquals(List.of("SUCURSAL_ASIGNADA", "SUCURSAL_CAMBIADA"), jdbc.queryForList(
                "SELECT accion FROM inv_auditoria WHERE empresa_id = ? AND entidad = 'Bodega' ORDER BY id",
                String.class, empresa));
    }

    @Test
    void conElCanalCaidoSeAceptaLaProyeccion() throws Exception {
        enviar(get("/api/v1/bodegas")).andExpect(status().isOk());
        canalCaido();

        crear("B-2", 2L).andExpect(status().isCreated()).andExpect(jsonPath("$.datos.sucursal.nombre").value("Sucursal 02"));
        crear("B-1", null).andExpect(status().isCreated()).andExpect(jsonPath("$.datos.sucursal.id").value(1));
    }

    @Test
    void conElCanalCaidoYSinProyeccionSoloFallanLasEscrituras() throws Exception {
        canalCaido();

        crear("B-2", 2L).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.codigoError").value("INV-SUC-003"));
        crear("B-1", null).andExpect(status().isServiceUnavailable());
        asignar(2).andExpect(status().isServiceUnavailable());
        enviar(get("/api/v1/bodegas")).andExpect(status().isOk())
                .andExpect(jsonPath("$.datos[0].sucursal.asignada").value(false))
                .andExpect(jsonPath("$.datos[0].sucursal.id").doesNotExist());
        enviar(patch("/api/v1/bodegas/" + e.bodega().getId()).content("{\"nombre\":\"Otra\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void laProyeccionSeRefrescaAlCaducarYUnEventoAntiguoSeIgnora() throws Exception {
        asignar(2).andExpect(status().isOk());
        consumidor.procesar(evento("Nombre nuevo", 3));
        consumidor.procesar(evento("Nombre antiguo", 2));
        canalCaido();
        enviar(get("/api/v1/bodegas/" + e.bodega().getId()))
                .andExpect(jsonPath("$.datos.sucursal.nombre").value("Nombre nuevo"));

        jdbc.update("UPDATE inv_sucursales SET sincronizada_en = now() - interval '1 hour' WHERE empresa_id = ?",
                empresa);
        canalCon(CASA_MATRIZ, sucursal(2, "Del canal", EstadoSucursal.ACTIVA, 4));
        enviar(get("/api/v1/bodegas/" + e.bodega().getId()))
                .andExpect(jsonPath("$.datos.sucursal.nombre").value("Del canal"));
    }

    @Test
    void laBodegaInicialSeAseguraUnaSolaVezYSoloConSuAccion() throws Exception {
        String token = TOKENS.deServicio("configuracion", "inventario", "inventario.aprovisionamiento.ejecutar");
        String cuerpo = "{\"sucursalId\":1,\"codigo\":\"BOD-01\",\"nombre\":\"Bodega principal\"}";
        for (boolean creada : new boolean[]{true, false}) {
            mvc.perform(put("/interno/v1/aprovisionamiento/bodega").header("Authorization", "Bearer " + token)
                            .header("X-Empresa-Id", empresa).contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.datos.codigo").value("BOD-01"))
                    .andExpect(jsonPath("$.datos.creada").value(creada));
        }
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM inv_bodegas WHERE empresa_id = ? AND codigo = 'BOD-01'",
                Integer.class, empresa));
        assertEquals(1L, jdbc.queryForObject(
                "SELECT sucursal_id FROM inv_bodegas WHERE empresa_id = ? AND codigo = 'BOD-01'", Long.class, empresa));
        mvc.perform(put("/interno/v1/aprovisionamiento/bodega")
                        .header("Authorization", "Bearer " + TOKENS.deServicio("configuracion", "inventario", ACCION))
                        .header("X-Empresa-Id", empresa).contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isForbidden());
    }

    @Test
    void elUsoDeLaSucursalExigeSuAccionYSoloVeLaEmpresaDelToken() throws Exception {
        crear("B-2", 2L).andExpect(status().isCreated());

        String token = TOKENS.deServicio("configuracion", "inventario", ACCION);
        uso(2, token, empresa).andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.bodegasActivas.length()").value(1))
                .andExpect(jsonPath("$.datos.bodegasActivas[0].codigo").value("B-2"))
                .andExpect(jsonPath("$.datos.bodegasActivas[0].nombre").value("Bodega B-2"));
        uso(1, token, empresa).andExpect(jsonPath("$.datos.bodegasActivas[0].codigo").value("B1"));
        uso(2, token, 999_998).andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.bodegasActivas.length()").value(0));
        uso(2, TOKENS.deServicio("configuracion", "inventario", "inventario.disponibilidad.consultar"), empresa)
                .andExpect(status().isForbidden());
        mvc.perform(get("/interno/v1/sucursales/2/uso").header("Authorization", AUTORIZACION))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void laSucursalPendienteSeListaYSeAsignaUnaSolaVez() throws Exception {
        contenedor(e, 7302, null, "4");
        autenticarAdministrador(empresa);
        enviar(get("/api/v1/bodegas/sucursal-pendiente")).andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.length()").value(1))
                .andExpect(jsonPath("$.datos[0].codigo").value("B1"))
                .andExpect(jsonPath("$.datos[0].activa").value(true));

        for (int vez = 0; vez < 2; vez++) {
            pendiente(e.bodega().getId(), 2).andExpect(status().isOk())
                    .andExpect(jsonPath("$.datos.sucursal.id").value(2))
                    .andExpect(jsonPath("$.datos.sucursal.asignada").value(true));
        }
        pendiente(e.bodega().getId(), 1).andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigoError").value("INV-SUC-004"));
        enviar(get("/api/v1/bodegas/sucursal-pendiente")).andExpect(jsonPath("$.datos.length()").value(0));
        assertEquals(List.of("SUCURSAL_ASIGNADA"), jdbc.queryForList(
                "SELECT accion FROM inv_auditoria WHERE empresa_id = ? AND entidad = 'Bodega'", String.class, empresa));
    }

    @Test
    void laAsignacionPendienteIncluyeInactivasYNoTocaOtrasEmpresas() throws Exception {
        var ajeno = escenario();
        autenticarAdministrador(empresa);
        jdbc.update("UPDATE inv_bodegas SET activo = false WHERE id = ?", e.bodega().getId());

        enviar(get("/api/v1/bodegas/sucursal-pendiente")).andExpect(jsonPath("$.datos.length()").value(1))
                .andExpect(jsonPath("$.datos[0].activa").value(false));
        pendiente(ajeno.bodega().getId(), 2).andExpect(status().isNotFound());
        pendiente(e.bodega().getId(), 99).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigoError").value("INV-SUC-001"));
        pendiente(e.bodega().getId(), 2).andExpect(status().isOk());
    }

    @Test
    void sinSerAdministradorNoSeVenNiSeAsignanLasPendientes() throws Exception {
        enviar(get("/api/v1/bodegas/sucursal-pendiente")).andExpect(status().isForbidden());
        pendiente(e.bodega().getId(), 2).andExpect(status().isForbidden());
    }

    private ResultActions pendiente(long bodega, long sucursal) throws Exception {
        return enviar(post("/api/v1/bodegas/" + bodega + "/sucursal").content("{\"sucursalId\":" + sucursal + "}"));
    }

    private ResultActions uso(long sucursal, String token, long deEmpresa) throws Exception {
        return mvc.perform(get("/interno/v1/sucursales/" + sucursal + "/uso").header("Authorization", "Bearer " + token)
                .header("X-Empresa-Id", deEmpresa));
    }

    private ResultActions enviar(MockHttpServletRequestBuilder peticion) throws Exception {
        return mvc.perform(peticion.header("Authorization", AUTORIZACION).contentType(MediaType.APPLICATION_JSON));
    }

    private ResultActions crear(String codigo, Long sucursal) throws Exception {
        return enviar(post("/api/v1/bodegas").content("{\"codigo\":\"" + codigo + "\",\"nombre\":\"Bodega " + codigo
                + "\"" + (sucursal == null ? "" : ",\"sucursalId\":" + sucursal) + "}"));
    }

    private ResultActions asignar(long sucursal) throws Exception {
        return enviar(patch("/api/v1/bodegas/" + e.bodega().getId()).content("{\"sucursalId\":" + sucursal + "}"));
    }

    private EventoIntegracion evento(String nombre, int version) {
        return new EventoIntegracion(UUID.randomUUID(), "configuracion.sucursal.actualizada", version, 1, empresa, 2L,
                java.time.OffsetDateTime.now(), "configuracion", null,
                Map.of("sucursalId", 2, "codigo", "002", "nombre", nombre, "esCasaMatriz", false, "activa", true));
    }

    private void canalCon(Sucursal... sucursales) {
        doReturn(List.of(sucursales)).when(canalEstructura).sucursales(anyLong());
        doReturn(Optional.empty()).when(canalEstructura).sucursal(anyLong(), anyLong());
        for (Sucursal s : sucursales) {
            doReturn(Optional.of(s)).when(canalEstructura).sucursal(empresa, s.id());
        }
    }

    private void canalCaido() {
        var caida = new FalloRemoto(503, null, null, "prueba-canal");
        doThrow(caida).when(canalEstructura).sucursales(anyLong());
        doThrow(caida).when(canalEstructura).sucursal(anyLong(), anyLong());
    }

    private static Sucursal sucursal(long id, String nombre, EstadoSucursal estado, long version) {
        return new Sucursal(id, "00" + id, nombre, false, estado, version);
    }
}
