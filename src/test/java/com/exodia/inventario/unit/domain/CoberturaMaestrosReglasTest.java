package com.exodia.inventario.unit.domain;

import com.exodia.inventario.aplicacion.comando.uso.VerificadorUso;
import com.exodia.inventario.domain.enums.EstadoStock;
import com.exodia.inventario.domain.enums.EstadoTransferenciaCodigo;
import com.exodia.inventario.domain.servicio.ValidadorEstadoTransferencia;
import com.exodia.inventario.exception.EnUsoException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Tag("unit")
class CoberturaMaestrosReglasTest {

    @Test
    void elEstadoDelStockIncluyeLosLimitesEnElRango() {
        BigDecimal minimo = new BigDecimal("2");
        BigDecimal maximo = new BigDecimal("5");

        assertThat(EstadoStock.de(BigDecimal.ONE, minimo, maximo)).isEqualTo(EstadoStock.DEBAJO);
        assertThat(EstadoStock.de(minimo, minimo, maximo)).isEqualTo(EstadoStock.EN_RANGO);
        assertThat(EstadoStock.de(maximo, minimo, maximo)).isEqualTo(EstadoStock.EN_RANGO);
        assertThat(EstadoStock.de(BigDecimal.TEN, minimo, maximo)).isEqualTo(EstadoStock.ARRIBA);
    }

    @Test
    void elCierreForzadoSoloCabeConMercaderiaEnElCamino() {
        var validador = new ValidadorEstadoTransferencia();
        var cierre = EstadoTransferenciaCodigo.CIERRE_FORZADO;

        assertThat(validador.esTransicionValida(EstadoTransferenciaCodigo.EN_TRANSITO, cierre)).isTrue();
        assertThat(validador.esTransicionValida(EstadoTransferenciaCodigo.RECIBIDO_PARCIAL, cierre)).isTrue();
        assertThat(validador.esTransicionValida(EstadoTransferenciaCodigo.BORRADOR, cierre)).isFalse();
        assertThat(validador.esTransicionValida(cierre, cierre)).isFalse();
    }

    @Test
    void elVerificadorDiceQueLoUsa() {
        VerificadorUso<String> verificador = new VerificadorUso<>() {
            @Override
            public List<String> usos(String agregado) {
                return agregado.equals("libre") ? List.of() : List.of("1 traslado abierto", "2 conteos en progreso");
            }

            @Override
            public String descripcion(String agregado) {
                return "la bodega " + agregado;
            }
        };

        verificador.exigirSinUso("libre");
        assertThatThrownBy(() -> verificador.exigirSinUso("B1"))
                .isInstanceOf(EnUsoException.class)
                .hasMessage("No se puede desactivar la bodega B1: 1 traslado abierto, 2 conteos en progreso");
    }
}
