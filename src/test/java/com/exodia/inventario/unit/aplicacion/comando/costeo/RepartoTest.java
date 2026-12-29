package com.exodia.inventario.unit.aplicacion.comando.costeo;

import com.exodia.inventario.aplicacion.comando.costeo.Reparto;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

@Tag("unit")
class RepartoTest {

    private static Reparto.Parte parte(long producto, String cantidad) {
        return new Reparto.Parte(producto, new BigDecimal(cantidad));
    }

    @Test
    void repartePorCantidadSinPerderNiInventarCentavos() {
        var partes = Reparto.porCantidad(Map.of(1L, new BigDecimal("10.00")),
                List.of(parte(1, "1"), parte(2, "5"), parte(1, "1"), parte(1, "1")));
        assertEquals(new BigDecimal("3.34"), partes.get(0));
        assertNull(partes.get(1));
        assertEquals(new BigDecimal("3.33"), partes.get(2));
        assertEquals(new BigDecimal("3.33"), partes.get(3));
    }

    @Test
    void elCentavoSobranteVaAlRestoMayor() {
        var partes = Reparto.porCantidad(Map.of(1L, new BigDecimal("0.01")),
                List.of(parte(1, "1"), parte(1, "3")));
        assertEquals(new BigDecimal("0.00"), partes.get(0));
        assertEquals(new BigDecimal("0.01"), partes.get(1));
    }
}
