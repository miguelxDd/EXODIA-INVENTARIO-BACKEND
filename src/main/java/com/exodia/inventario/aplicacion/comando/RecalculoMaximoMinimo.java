package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.domain.evento.StockBajoMinimoEvent;
import com.exodia.inventario.domain.modelo.extension.MaximoMinimo;
import com.exodia.inventario.repository.extension.MaximoMinimoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class RecalculoMaximoMinimo {

    private final MaximoMinimoRepository reglas;
    private final SaldoMaximoMinimo saldos;
    private final ApplicationEventPublisher eventos;

    /** Con {@code avisarSiempre} en falso solo avisa lo que acaba de quedar bajo el mínimo. */
    @Transactional
    public void recalcular(Long empresaId, Long bodegaId, Long productoId, boolean avisarSiempre) {
        reglas.bloquearRecalculo("maxmin:" + empresaId);
        var actuales = saldos.de(empresaId, bodegaId, productoId);
        int alertas = 0;
        for (MaximoMinimo regla : reglas.buscar(empresaId, bodegaId, productoId)) {
            BigDecimal saldo = actuales.de(regla);
            boolean debajo = saldo.compareTo(regla.getStockMinimo()) < 0;
            boolean yaEstaba = regla.getStockActualCalculado() != null
                    && regla.getStockActualCalculado().compareTo(regla.getStockMinimo()) < 0;
            reglas.guardarVerificacion(regla.getId(), saldo, OffsetDateTime.now());
            if (debajo && (avisarSiempre || !yaEstaba)) {
                eventos.publishEvent(new StockBajoMinimoEvent(empresaId, regla.getProductoId(),
                        regla.getBodega().getId(), saldo, regla.getStockMinimo()));
                alertas++;
            }
        }
        log.info("Maximos/minimos verificados en la empresa {}: {} alertas", empresaId, alertas);
    }
}
