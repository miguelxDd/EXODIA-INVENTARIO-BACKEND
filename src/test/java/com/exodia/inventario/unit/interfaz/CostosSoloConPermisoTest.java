package com.exodia.inventario.unit.interfaz;

import com.exodia.inventario.interfaz.dto.response.TotalStockResponse;
import com.exodia.inventario.interfaz.rest.acceso.CostosSoloConPermisoAdvice;
import com.exodia.inventario.interfaz.rest.acceso.OmisionDeCostos;
import com.exodia.sesion.autorizacion.Autorizacion;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@Tag("unit")
class CostosSoloConPermisoTest {
    private final JsonMapper mapper = JsonMapper.builder().addModule(new OmisionDeCostos()).build();
    private final TotalStockResponse total = new TotalStockResponse(2, BigDecimal.TEN);

    @AfterEach
    void limpiar() {
        RequestContextHolder.resetRequestAttributes();
    }

    private String responder(String ruta, boolean conPermiso) {
        var peticion = new MockHttpServletRequest("GET", ruta);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(peticion));
        var autorizacion = mock(Autorizacion.class);
        when(autorizacion.tiene("inventario.costo.consultar")).thenReturn(conPermiso);
        new CostosSoloConPermisoAdvice(autorizacion).beforeBodyWrite(total, null, null, null,
                new ServletServerHttpRequest(peticion), null);
        return mapper.writeValueAsString(total);
    }

    @Test
    void sinPermisoLaApiNoEntregaCostos() {
        String json = responder("/api/v1/inventario/stock/consolidado/total", false);
        assertFalse(json.contains("valorTotal"));
        assertTrue(json.contains("contenedores"));
    }

    @Test
    void conPermisoOPorElCanalInternoSeEntregan() {
        assertTrue(responder("/api/v1/inventario/stock/consolidado/total", true).contains("valorTotal"));
        assertTrue(responder("/interno/v1/stock/disponible-fefo", false).contains("valorTotal"));
    }

    @Test
    void fueraDeUnaRespuestaNoSeOmiteNada() {
        assertTrue(mapper.writeValueAsString(total).contains("valorTotal"));
    }
}
