package com.exodia.inventario.unit.dominio.servicio;

import com.exodia.inventario.domain.enums.Magnitud;
import com.exodia.inventario.domain.enums.TipoOperacionConversion;
import com.exodia.inventario.domain.servicio.EquivalenciaUnidad;
import com.exodia.inventario.domain.vo.Equivalencia;
import com.exodia.inventario.domain.vo.MedidaUnidad;
import com.exodia.inventario.domain.vo.ReglaConversion;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("unit")
class EquivalenciaUnidadTest {

    private static final long KG = 1, LB = 2, UNIDAD = 3, CAJA = 4;

    private final Map<Long, MedidaUnidad> medidas = new HashMap<>(Map.of(
            KG, new MedidaUnidad(Magnitud.MASA, BigDecimal.ONE),
            LB, new MedidaUnidad(Magnitud.MASA, new BigDecimal("0.45359237")),
            UNIDAD, new MedidaUnidad(Magnitud.CONTEO, BigDecimal.ONE),
            CAJA, new MedidaUnidad(Magnitud.OTRA, null)));
    private ReglaConversion regla;
    private final EquivalenciaUnidad equivalencias = new EquivalenciaUnidad(
            (empresa, unidad) -> Optional.ofNullable(medidas.get(unidad)),
            (empresa, producto, origen, destino) -> Optional.ofNullable(regla)
                    .filter(r -> r.unidadOrigenId() == origen || r.unidadOrigenId() == destino));

    private Equivalencia de(long origen, long destino) {
        return equivalencias.resolver(1, 9L, origen, destino).orElseThrow();
    }

    @Test
    void libraYKilogramoSonExactosYSimetricos() {
        assertEquals(new BigDecimal("0.45359237"), de(LB, KG).convertir(BigDecimal.ONE, 8));
        BigDecimal kilos = de(LB, KG).convertir(BigDecimal.ONE, 8);
        assertEquals(new BigDecimal("1.000000"), de(KG, LB).convertir(kilos, 6));
        assertEquals(new BigDecimal("2.204622621849"), de(KG, LB).factor());
        assertEquals(new BigDecimal("50.7063"), de(KG, LB).convertir(new BigDecimal("23"), 4));
        assertEquals(new BigDecimal("0.498952"), de(KG, LB).convertirUnitario(new BigDecimal("1.10"), 6));
    }

    @Test
    void entreMagnitudesDistintasOPropiasSoloValeUnaRegla() {
        assertTrue(equivalencias.resolver(1, 9L, UNIDAD, KG).isEmpty());
        assertTrue(equivalencias.resolver(1, 9L, CAJA, UNIDAD).isEmpty());
        assertEquals(new BigDecimal("1"), de(CAJA, CAJA).factor());

        regla = new ReglaConversion(7, null, CAJA, new BigDecimal("12"), TipoOperacionConversion.MULTIPLICAR);
        assertEquals(new BigDecimal("24.000000"), de(CAJA, UNIDAD).convertir(new BigDecimal("2"), 6));
        assertEquals(new BigDecimal("1.000000"), de(UNIDAD, CAJA).convertir(new BigDecimal("12"), 6));
    }

    @Test
    void laMagnitudComunPrevaleceSobreUnaReglaDeLaEmpresa() {
        regla = new ReglaConversion(7, null, LB, new BigDecimal("0.45"), TipoOperacionConversion.MULTIPLICAR);

        assertEquals(new BigDecimal("0.45359237"), de(LB, KG).factor());
    }
}
