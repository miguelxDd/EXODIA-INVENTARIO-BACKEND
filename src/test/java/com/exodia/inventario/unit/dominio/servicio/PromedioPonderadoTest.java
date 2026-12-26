package com.exodia.inventario.unit.dominio.servicio;

import com.exodia.inventario.aplicacion.comando.costeo.ClasificadorOrigenCosto;
import com.exodia.inventario.domain.enums.ClaseCosto;
import com.exodia.inventario.domain.enums.OrigenCosto;
import com.exodia.inventario.domain.enums.TipoOperacionCodigo;
import com.exodia.inventario.domain.enums.TipoRecepcion;
import com.exodia.inventario.domain.modelo.extension.ConfigMerma;
import com.exodia.inventario.domain.politica.MermaPorPorcentaje;
import com.exodia.inventario.domain.politica.PromedioPonderado;
import com.exodia.inventario.domain.vo.SaldoCosto;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.infraestructura.integracion.TerceroAdapter;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Tag("unit")
class PromedioPonderadoTest {

    private final PromedioPonderado metodo = new PromedioPonderado();
    private final SaldoCosto vacio = new SaldoCosto(1, 2, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);

    private static BigDecimal n(String valor) {
        return new BigDecimal(valor);
    }

    @Test
    void laUltimaSalidaNoDejaResiduoYConservaElUltimoCosto() {
        var entrada = metodo.entrada(vacio, n("3"), n("10")).saldo();
        var parcial = metodo.salida(entrada, n("1"));
        var total = metodo.salida(parcial.saldo(), n("2"));

        assertEquals(0, parcial.importe().add(total.importe()).compareTo(n("-10")));
        assertEquals(0, total.saldo().importe().signum());
        assertEquals(0, total.saldo().costoVigente().compareTo(n("3.3333333334")));
    }

    @Test
    void laRevalorizacionCambiaElPromedioYNoAdmiteValorNegativo() {
        var saldo = metodo.entrada(vacio, n("10"), n("50")).saldo();

        assertEquals(0, metodo.revalorizacion(saldo, n("-10")).saldo().costoVigente().compareTo(n("4")));
        assertThrows(OperacionInvalidaException.class, () -> metodo.revalorizacion(saldo, n("-51")));
    }

    @Test
    void cadaTipoDeOperacionTieneSuClaseDeCosto() {
        assertEquals(ClaseCosto.INTERNO, ClaseCosto.de(TipoOperacionCodigo.SALIDA_TRANSFERENCIA));
        assertEquals(ClaseCosto.SALIDA, ClaseCosto.de(TipoOperacionCodigo.MERMA));
        for (var tipo : TipoOperacionCodigo.values()) {
            ClaseCosto.de(tipo);
        }
    }

    @Test
    void elOrigenDelCostoDistingueImportacionPorPaisODeclaracion() {
        var clasificador = new ClasificadorOrigenCosto();

        assertEquals(OrigenCosto.IMPORTACION,
                clasificador.clasificar(TipoRecepcion.MANUAL, null, new TerceroAdapter.Tercero("P", "GT")));
        assertEquals(OrigenCosto.IMPORTACION, clasificador.clasificar(TipoRecepcion.ORDEN_COMPRA, "DM", null));
        assertEquals(OrigenCosto.COMPRA_LOCAL,
                clasificador.clasificar(TipoRecepcion.MANUAL, "03", new TerceroAdapter.Tercero("P", "SV")));
    }

    @Test
    void laMermaSugeridaEsElPorcentajeConTope() {
        var estrategia = new MermaPorPorcentaje();
        var config = ConfigMerma.builder().porcentajeMerma(n("5")).cantidadFijaMerma(n("8")).build();

        assertEquals(0, estrategia.sugerir(config, n("100")).compareTo(n("5")));
        assertEquals(0, estrategia.sugerir(config, n("400")).compareTo(n("8")));
        assertEquals(0, estrategia.sugerir(null, n("100")).signum());
    }
}
