package com.exodia.inventario.unit.dominio.estructura;

import com.exodia.inventario.domain.enums.TipoNodo;
import com.exodia.inventario.domain.politica.EstrategiaCodigoEstructura;
import com.exodia.inventario.domain.politica.EstrategiaCodigoPorDefecto;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Tag("unit")
class EstrategiaCodigoPorDefectoTest {

    private final EstrategiaCodigoEstructura estrategia = new EstrategiaCodigoPorDefecto();

    @Test
    void prefijosPorTipo() {
        assertEquals("Z", estrategia.prefijo(TipoNodo.ZONA));
        assertEquals("P", estrategia.prefijo(TipoNodo.PASILLO));
        assertEquals("E", estrategia.prefijo(TipoNodo.ESTANTE));
        assertEquals("N", estrategia.prefijo(TipoNodo.NIVEL));
    }

    @Test
    void segmentoNormalizaYAgregaPrefijoUnaSolaVez() {
        assertEquals("P03", estrategia.segmento(TipoNodo.PASILLO, "03"));
        assertEquals("P03", estrategia.segmento(TipoNodo.PASILLO, "p03"));
        assertEquals("ZFRIO", estrategia.segmento(TipoNodo.ZONA, "frio"));
        assertEquals("N4", estrategia.segmento(TipoNodo.NIVEL, " 4 "));
        assertEquals("EA1", estrategia.segmento(TipoNodo.ESTANTE, "a-1"));
    }

    @Test
    void segmentoRechazaVacioYDemasiadoLargo() {
        assertThrows(IllegalArgumentException.class, () -> estrategia.segmento(TipoNodo.ZONA, "--"));
        assertThrows(IllegalArgumentException.class, () -> estrategia.segmento(TipoNodo.ZONA, "A".repeat(25)));
    }

    @Test
    void valorEsLaInversaDelSegmento() {
        for (TipoNodo tipo : TipoNodo.values()) {
            for (String texto : new String[]{"01", "A", "FRIO", "7"}) {
                assertEquals(texto, estrategia.valor(tipo, estrategia.segmento(tipo, texto)));
            }
        }
    }

    @Test
    void numeracionConRellenoDeCeros() {
        assertEquals("P03", estrategia.segmentoNumerado(TipoNodo.PASILLO, null, 3, 2));
        assertEquals("E0007", estrategia.segmentoNumerado(TipoNodo.ESTANTE, "", 7, 4));
        assertEquals("R12", estrategia.segmentoNumerado(TipoNodo.ESTANTE, "r", 12, 2));
        assertEquals("N4", estrategia.segmentoNumerado(TipoNodo.NIVEL, null, 4, 1));
    }

    @Test
    void componeCodigoCompletoYCodigoDeBarras() {
        assertEquals("Z01", estrategia.codigoCompleto(null, "Z01"));
        assertEquals("Z01-P03-E02-N4",
                estrategia.codigoCompleto(estrategia.codigoCompleto(estrategia.codigoCompleto("Z01", "P03"), "E02"), "N4"));
        assertEquals("B01-Z01-P03", estrategia.codigoBarras("B01", "Z01-P03"));
    }
}
