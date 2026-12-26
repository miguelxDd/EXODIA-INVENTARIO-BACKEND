package com.exodia.inventario.unit.dominio.estructura;

import com.exodia.inventario.domain.enums.TipoNodo;
import com.exodia.inventario.domain.politica.PoliticaJerarquiaEstructura;
import com.exodia.inventario.domain.politica.PoliticaJerarquiaPorDefecto;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;

import static com.exodia.inventario.domain.enums.TipoNodo.ESTANTE;
import static com.exodia.inventario.domain.enums.TipoNodo.NIVEL;
import static com.exodia.inventario.domain.enums.TipoNodo.PASILLO;
import static com.exodia.inventario.domain.enums.TipoNodo.ZONA;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("unit")
class PoliticaJerarquiaPorDefectoTest {

    private final PoliticaJerarquiaEstructura politica = new PoliticaJerarquiaPorDefecto();

    @Test
    void raizAdmiteZonaOPasillo() {
        assertEquals(EnumSet.of(ZONA, PASILLO), politica.hijosPermitidos(null));
    }

    @Test
    void cadaTipoAdmiteSoloSusHijos() {
        assertEquals(EnumSet.of(PASILLO, ESTANTE), politica.hijosPermitidos(ZONA));
        assertEquals(EnumSet.of(ESTANTE), politica.hijosPermitidos(PASILLO));
        assertEquals(EnumSet.of(NIVEL), politica.hijosPermitidos(ESTANTE));
        assertTrue(politica.hijosPermitidos(NIVEL).isEmpty());
    }

    @Test
    void rechazaSaltosYCiclos() {
        assertFalse(politica.permite(null, NIVEL));
        assertFalse(politica.permite(ZONA, NIVEL));
        assertFalse(politica.permite(PASILLO, ZONA));
        assertFalse(politica.permite(ESTANTE, ESTANTE));
        assertFalse(politica.permite(ZONA, null));
    }

    @Test
    void puedeSustituirseSinTocarLosServicios() {
        PoliticaJerarquiaEstructura plana = (padre, hijo) -> padre == null && hijo == ESTANTE
                || padre == ESTANTE && hijo == NIVEL;
        assertTrue(plana.permite(null, ESTANTE));
        assertFalse(plana.permite(null, ZONA));
        assertEquals(EnumSet.of(ESTANTE), plana.hijosPermitidos(null));
        assertEquals(EnumSet.of(TipoNodo.NIVEL), plana.hijosPermitidos(ESTANTE));
    }
}
