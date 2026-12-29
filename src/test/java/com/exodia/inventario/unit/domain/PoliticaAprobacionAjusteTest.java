package com.exodia.inventario.unit.domain;

import com.exodia.inventario.domain.enums.ModoAprobacionAjuste;
import com.exodia.inventario.domain.politica.PoliticaAprobacionAjuste;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("unit")
class PoliticaAprobacionAjusteTest {

    private static boolean requiere(ModoAprobacionAjuste modo, String umbralUnidades, String umbralValor,
                                    String unidades, String valor) {
        return PoliticaAprobacionAjuste.requiere(modo,
                umbralUnidades == null ? null : new BigDecimal(umbralUnidades),
                umbralValor == null ? null : new BigDecimal(umbralValor),
                new BigDecimal(unidades), new BigDecimal(valor));
    }

    @Test
    void nuncaYSiempreNoMiranUmbrales() {
        assertFalse(requiere(ModoAprobacionAjuste.NUNCA, "0", "0", "100", "100"));
        assertTrue(requiere(ModoAprobacionAjuste.SIEMPRE, null, null, "0", "0"));
    }

    @Test
    void sobreUmbralExigeSuperarAlgunoDeLosFijados() {
        var modo = ModoAprobacionAjuste.SOBRE_UMBRAL;
        assertFalse(requiere(modo, "5", "100", "5", "100"));
        assertTrue(requiere(modo, "5", "100", "5.000001", "0"));
        assertTrue(requiere(modo, "5", "100", "1", "100.01"));
        assertFalse(requiere(modo, "5", null, "1", "9999"));
        assertFalse(requiere(modo, null, "100", "9999", "1"));
    }
}
