package com.exodia.inventario.unit.domain;

import com.exodia.inventario.domain.servicio.EquivalenciaHistorica;
import com.exodia.inventario.domain.servicio.EquivalenciaUnidad;
import com.exodia.inventario.domain.servicio.HistorialCambiosUnidad.Paso;
import com.exodia.inventario.domain.vo.Equivalencia;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("unit")
class EquivalenciaHistoricaTest {

    private static final long KG = 1;
    private static final long UND = 2;
    private static final long LB = 3;

    private final EquivalenciaUnidad sinReglas = new EquivalenciaUnidad(
            (empresa, unidad) -> Optional.empty(), (empresa, producto, origen, destino) -> Optional.empty());

    private final EquivalenciaHistorica historica = new EquivalenciaHistorica((empresa, producto) -> List.of(
            new Paso(KG, UND, factor("100")), new Paso(UND, LB, factor("0.01"))), sinReglas);

    private static Equivalencia factor(String valor) {
        return new Equivalencia(new BigDecimal(valor), BigDecimal.ONE);
    }

    @Test
    void encadenaLosCambiosDesdeLaUnidadDelDocumento() {
        var deKg = historica.porCambios(1, 1, KG, LB).orElseThrow();
        assertEquals(0, new BigDecimal("2").compareTo(deKg.convertir(new BigDecimal("2"), 6)));
        var deUnidades = historica.aBase(1, 1, UND, LB).orElseThrow();
        assertEquals(0, new BigDecimal("1").compareTo(deUnidades.convertir(new BigDecimal("100"), 6)));
    }

    @Test
    void laBaseVigenteNoSeConvierte() {
        assertTrue(historica.porCambios(1, 1, LB, LB).isEmpty());
        assertEquals(Equivalencia.IDENTIDAD, historica.aBase(1, 1, LB, LB).orElseThrow());
    }
}
