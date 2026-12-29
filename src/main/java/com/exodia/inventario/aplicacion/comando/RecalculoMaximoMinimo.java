package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.domain.modelo.catalogo.Unidad;
import com.exodia.inventario.domain.modelo.extension.MaximoMinimo;
import com.exodia.inventario.infraestructura.integracion.EventosNotificaciones;
import com.exodia.inventario.repository.extension.MaximoMinimoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class RecalculoMaximoMinimo {

    private final com.exodia.inventario.aplicacion.acceso.AlcanceBodegas alcanceBodegas;
    private final MaximoMinimoRepository reglas;
    private final SaldoMaximoMinimo saldos;
    private final EventosNotificaciones eventos;

    /** Avisa una sola vez al cruzar el mínimo y se rearma cuando el saldo vuelve a alcanzarlo. */
    @Transactional
    public void recalcular(Long empresaId, Long bodegaId, Long productoId) {
        var bodegas = alcanceBodegas.pedida(empresaId, bodegaId);
        if (bodegas.isEmpty()) recalcularBodega(empresaId, null, productoId);
        else bodegas.stream().sorted().forEach(b -> recalcularBodega(empresaId, b, productoId));
    }

    private void recalcularBodega(Long empresaId, Long bodegaId, Long productoId) {
        // El saldo se lee después del bloqueo: así ve lo confirmado por quien lo tenía.
        var bloqueadas = reglas.bloquear(empresaId, bodegaId, productoId);
        if (bloqueadas.isEmpty()) return;
        var actuales = saldos.de(empresaId, bodegaId, productoId);
        for (MaximoMinimo regla : bloqueadas) {
            BigDecimal saldo = actuales.de(regla);
            reglas.guardarVerificacion(regla.getId(), saldo, OffsetDateTime.now());
            if (saldo.compareTo(regla.getStockMinimo()) >= 0) {
                reglas.rearmarAviso(regla.getId());
            } else if (reglas.marcarAvisado(regla.getId()) == 1) {
                log.warn("Stock bajo minimo: empresa={}, producto={}, bodega={}, actual={}, minimo={}", empresaId,
                        regla.getProductoId(), regla.getBodega().getId(), saldo, regla.getStockMinimo());
                eventos.stockBajoMinimo(empresaId, regla.getProductoId(), regla.getBodega().getId(),
                        regla.getBodega().getNombre(), saldo, regla.getStockMinimo(),
                        simbolo(regla.getUnidad()));
            }
        }
    }

    private static String simbolo(Unidad unidad) {
        return unidad.getAbreviatura() == null || unidad.getAbreviatura().isBlank()
                ? unidad.getCodigo() : unidad.getAbreviatura();
    }
}
