package com.exodia.inventario.infraestructura.listener;

import com.exodia.inventario.domain.enums.TipoReferencia;
import com.exodia.inventario.domain.evento.*;
import com.exodia.inventario.repository.costeo.CostoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * Importe valorizado, con signo, de lo que un evento movió en el inventario.
 * Los movimientos internos no cambian el valor y no llevan monto.
 */
@Component
@RequiredArgsConstructor
public class MontoValorizado {

    private final CostoRepository costos;

    @Transactional(readOnly = true)
    public BigDecimal de(Object evento) {
        return switch (evento) {
            case InventarioRecibidoEvent e -> de(e.empresaId(), TipoReferencia.RECEPCION, e.recepcionId());
            case StockAjustadoEvent e -> de(e.empresaId(), TipoReferencia.AJUSTE, e.ajusteId());
            case PickingCompletadoEvent e -> de(e.empresaId(), TipoReferencia.PICKING, e.ordenPickingId());
            case ConteoAplicadoEvent e -> de(e.empresaId(), TipoReferencia.CONTEO_FISICO, e.conteoId());
            case VentaFacturadaAjustadaEvent e -> de(e.empresaId(), TipoReferencia.VENTA, e.ventaId());
            case MermaRegistradaEvent e -> costos.importeDeMerma(e.empresaId(), e.mermaId());
            default -> null;
        };
    }

    private BigDecimal de(long empresaId, TipoReferencia tipo, long referenciaId) {
        return costos.importeDe(empresaId, tipo.name(), referenciaId, 0);
    }
}
