package com.exodia.inventario.unit.domain;

import com.exodia.inventario.domain.enums.SemaforoVencimiento;
import com.exodia.inventario.domain.servicio.CodigosImpresos;
import com.exodia.inventario.domain.servicio.EvaluadorVencimiento;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

@Tag("unit")
class AlcanceYSalidaDominioTest {

    private final LocalDate hoy = LocalDate.of(2026, 6, 1);

    @Test
    void elSemaforoRespetaLosLimites() {
        EvaluadorVencimiento evaluador = new EvaluadorVencimiento(hoy, 30, 90);

        assertEquals(SemaforoVencimiento.SIN_VENCIMIENTO, evaluador.evaluar(null));
        assertEquals(SemaforoVencimiento.VENCIDO, evaluador.evaluar(hoy.minusDays(1)));
        assertEquals(SemaforoVencimiento.CRITICO, evaluador.evaluar(hoy.plusDays(30)));
        assertEquals(SemaforoVencimiento.PROXIMO, evaluador.evaluar(hoy.plusDays(31)));
        assertEquals(SemaforoVencimiento.PROXIMO, evaluador.evaluar(hoy.plusDays(90)));
        assertEquals(SemaforoVencimiento.VIGENTE, evaluador.evaluar(hoy.plusDays(91)));
    }

    @Test
    void losCodigosDeBodegaYLoteNoChocan() {
        assertEquals("BOD-CENTRAL", CodigosImpresos.bodega("CENTRAL"));
        assertEquals("BOD-SECUNDARIA", CodigosImpresos.bodega("BOD-SECUNDARIA"));
        assertEquals(java.util.List.of("BOD-SECUNDARIA", "BOD-BOD-SECUNDARIA"),
                CodigosImpresos.codigosDeBodega("BOD-BOD-SECUNDARIA"));
        assertEquals("BOD-CENTRAL-Z01", CodigosImpresos.enBodega("BOD-CENTRAL", "Z01"));
        assertEquals("BOD-CENTRAL-A1", CodigosImpresos.enBodega("BOD-CENTRAL", "BOD-CENTRAL-A1"));
        assertEquals("LOT-00000042", CodigosImpresos.lote(42L));
    }
}
