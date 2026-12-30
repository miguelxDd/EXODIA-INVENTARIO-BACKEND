package com.exodia.inventario.integration;

import com.exodia.inventario.aplicacion.comando.costeo.DatosValoracion;
import com.exodia.inventario.aplicacion.consulta.SaldoAlCorteQueryService;
import com.exodia.inventario.infraestructura.integracion.EventosValorizacion;
import org.springframework.beans.factory.annotation.Autowired;
import com.exodia.inventario.domain.enums.TipoOperacionCodigo;
import com.exodia.inventario.domain.enums.TipoReferencia;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class ValorizacionEventoIntegrationTest extends EventosNotificacionesBase {

    @Autowired EventosValorizacion valorizados;
    @Autowired SaldoAlCorteQueryService cortes;

    private void mover(Contenedor c, TipoOperacionCodigo tipo, String cantidad, TipoReferencia referencia, long id,
                       String costo) {
        var datos = costo == null ? DatosValoracion.ninguno()
                : new DatosValoracion(new BigDecimal(costo), null, null, null, null, null);
        operaciones.crearOperacion(c, tipo, new BigDecimal(cantidad), "prueba", referencia, id, null, datos);
    }

    @Test
    void unHechoPorDocumentoAlPromedioVigente() {
        var e = escenario();
        var c = contenedor(e, 7001L, null, null);
        en(() -> {
            mover(c, TipoOperacionCodigo.RECEPCION, "10", TipoReferencia.RECEPCION, 11, "1");
            mover(c, TipoOperacionCodigo.RECEPCION, "10", TipoReferencia.RECEPCION, 11, "3");
        });
        en(() -> {
            valorizados.nombrar(TipoReferencia.VENTA, 22L, "VE-000022");
            mover(c, TipoOperacionCodigo.AJUSTE_VENTA, "5", TipoReferencia.VENTA, 22, null);
        });
        en(() -> mover(c, TipoOperacionCodigo.MERMA, "2", TipoReferencia.AJUSTE, 33, null));

        var entradas = eventos(e, "inventario.recepcion.valorizada");
        assertThat(entradas).hasSize(1);
        assertThat(entradas.getFirst().at("/datos/importes/costo").asText()).isEqualTo("40.00");
        assertThat(entradas.getFirst().at("/datos/atributos/naturaleza").asText()).isEqualTo("COMPRA");
        assertThat(eventos(e, "inventario.salida.valorizada"))
                .extracting(n -> n.at("/datos/atributos/naturaleza").asText() + " "
                        + n.at("/datos/importes/costo").asText())
                .containsExactly("VENTA 10.00", "MERMA 4.00");
        assertThat(eventos(e, "inventario.salida.valorizada"))
                .extracting(n -> n.at("/datos/documento/numero").asText()).first().isEqualTo("VE-000022");
        assertThat(entradas.getFirst().at("/datos/documento/numero").asText())
                .as("sin documento numerado, el contenedor").isEqualTo(c.getCodigoBarras());
        var hoy = java.time.LocalDate.now(java.time.ZoneId.of("America/El_Salvador"));
        assertThat(cortes.valor(c.getEmpresa().getId(), hoy).saldo()).isEqualByComparingTo("26.00");
        assertThat(cortes.valor(c.getEmpresa().getId(), hoy.minusDays(1)).saldo()).isEqualByComparingTo("0");
    }

    @Test
    void loInternoYLoDeshechoNoPublican() {
        var e = escenario();
        var c = contenedor(e, 7002L, null, "4");
        int antes = eventos(e, "inventario.salida.valorizada").size();
        en(() -> mover(c, TipoOperacionCodigo.SALIDA_MOVIMIENTO, "1", TipoReferencia.MOVIMIENTO, 1, null));
        try {
            en(() -> {
                mover(c, TipoOperacionCodigo.MERMA, "1", TipoReferencia.AJUSTE, 2, null);
                throw new IllegalStateException("se deshace");
            });
        } catch (IllegalStateException esperado) {
            assertThat(esperado).hasMessage("se deshace");
        }
        en(() -> mover(c, TipoOperacionCodigo.AJUSTE_NEGATIVO, "1", TipoReferencia.AJUSTE, 3, null));

        assertThat(eventos(e, "inventario.salida.valorizada")).hasSize(antes + 1);
        assertThat(eventos(e, "inventario.recepcion.valorizada"))
                .extracting(n -> n.at("/datos/atributos/naturaleza").asText()).containsExactly("SOBRANTE");
    }
}
