package com.exodia.inventario.unit.aplicacion.consulta;

import com.exodia.inventario.aplicacion.consulta.ValorizacionAuxiliar;
import com.exodia.inventario.repository.costeo.LibroCostoRepository.Asiento;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

@Tag("unit")
class ValorizacionAuxiliarTest {

    private static final OffsetDateTime DIA = OffsetDateTime.parse("2026-01-01T10:00:00Z");

    private static Asiento asiento(long id, long bodega, int cantidad, int saldo, int saldoImporte, int dia) {
        return new Asiento(id, DIA.plusDays(dia), bodega, 7L, BigDecimal.valueOf(cantidad), BigDecimal.ZERO,
                BigDecimal.valueOf(saldo), BigDecimal.valueOf(saldoImporte), BigDecimal.ONE, false);
    }

    @Test
    void elSaldoFinalDeUnaBodegaUsaElPromedioVigenteAlCierreDelPeriodo() {
        var libro = List.of(asiento(1, 1, 10, 10, 20, 0), asiento(2, 2, 10, 20, 80, 1),
                asiento(3, 2, 20, 40, 400, 5));
        var auxiliar = new ValorizacionAuxiliar(libro, java.util.Set.of(1L), null, DIA.plusDays(2));

        var paso = auxiliar.avanzar(1);

        assertEquals(0, BigDecimal.valueOf(20).compareTo(paso.saldoValorPromedio()));
        assertEquals(7L, paso.unidadBaseId());
        assertEquals(0, BigDecimal.valueOf(40).compareTo(auxiliar.saldoFinalValor()));
    }
}
