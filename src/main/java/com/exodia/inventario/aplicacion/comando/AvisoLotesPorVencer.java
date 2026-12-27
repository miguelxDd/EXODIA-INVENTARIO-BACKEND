package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.aplicacion.comando.costeo.RelojInventario;
import com.exodia.inventario.infraestructura.integracion.EventosNotificaciones;
import com.exodia.inventario.repository.contenedor.AvisoLoteRepository;
import com.exodia.inventario.repository.contenedor.AvisoLoteRepository.Saldo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AvisoLotesPorVencer {

    private final AvisoLoteRepository lotes;
    private final ConfiguracionEmpresaService configuraciones;
    private final EventosNotificaciones eventos;
    private final RelojInventario reloj;

    /** Un aviso por lote y día; devuelve los anotados en esta pasada. */
    @Transactional
    public int avisar(Long empresaId) {
        LocalDate hoy = RelojInventario.fecha(reloj.ahora());
        int dias = configuraciones.obtenerEntidadOCrear(empresaId).getDiasAlertaVencimiento();
        var porLote = lotes.porVencer(empresaId, hoy, hoy.plusDays(dias)).stream()
                .collect(Collectors.groupingBy(Saldo::loteId, LinkedHashMap::new, Collectors.toList()));
        int avisos = 0;
        for (var saldos : porLote.values()) {
            var primero = saldos.getFirst();
            if (!lotes.reservarAviso(empresaId, primero.loteId(), hoy)) continue;
            List<String> bodegas = saldos.stream().map(Saldo::bodega).distinct().toList();
            // Cantidades en unidades distintas no se suman: se omiten del aviso.
            boolean unaUnidad = saldos.stream().map(Saldo::unidad).distinct().count() == 1;
            eventos.lotePorVencer(empresaId, primero.productoId(), primero.loteId(), primero.numeroLote(),
                    String.join(", ", bodegas), primero.vence(), ChronoUnit.DAYS.between(hoy, primero.vence()),
                    unaUnidad ? saldos.stream().map(Saldo::cantidad).reduce(BigDecimal.ZERO, BigDecimal::add) : null,
                    unaUnidad ? primero.unidad() : null);
            avisos++;
        }
        return avisos;
    }
}
