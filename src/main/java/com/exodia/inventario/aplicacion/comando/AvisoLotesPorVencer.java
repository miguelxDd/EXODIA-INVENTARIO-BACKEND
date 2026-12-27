package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.aplicacion.comando.costeo.RelojInventario;
import com.exodia.inventario.domain.enums.NivelVencimiento;
import com.exodia.inventario.domain.enums.SemaforoVencimiento;
import com.exodia.inventario.domain.servicio.EvaluadorVencimiento;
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

    /** Un aviso al entrar en el plazo y otro al pasar a crítico; devuelve los anotados en esta pasada. */
    @Transactional
    public int avisar(Long empresaId) {
        LocalDate hoy = RelojInventario.fecha(reloj.ahora());
        var configuracion = configuraciones.obtenerEntidadOCrear(empresaId);
        int dias = configuracion.getDiasAlertaVencimiento();
        var evaluador = new EvaluadorVencimiento(hoy, configuracion.getDiasAlertaCritica(), dias);
        var porLote = lotes.porVencer(empresaId, hoy, hoy.plusDays(dias)).stream()
                .collect(Collectors.groupingBy(Saldo::loteId, LinkedHashMap::new, Collectors.toList()));
        int avisos = 0;
        for (var saldos : porLote.values()) {
            var primero = saldos.getFirst();
            var nivel = evaluador.evaluar(primero.vence()) == SemaforoVencimiento.CRITICO
                    ? NivelVencimiento.CRITICO : NivelVencimiento.PLAZO;
            if (!lotes.reservarAviso(empresaId, primero.loteId(), nivel, hoy)) continue;
            // Quien entra ya en crítico no recibe después el aviso de plazo aunque cambien los días.
            if (nivel == NivelVencimiento.CRITICO) {
                lotes.reservarAviso(empresaId, primero.loteId(), NivelVencimiento.PLAZO, hoy);
            }
            List<String> bodegas = saldos.stream().map(Saldo::bodega).distinct().toList();
            // Cantidades en unidades distintas no se suman: se omiten del aviso.
            boolean unaUnidad = saldos.stream().map(Saldo::unidad).distinct().count() == 1;
            eventos.lotePorVencer(empresaId, primero.productoId(), primero.loteId(), primero.numeroLote(),
                    String.join(", ", bodegas), primero.vence(), ChronoUnit.DAYS.between(hoy, primero.vence()),
                    unaUnidad ? saldos.stream().map(Saldo::cantidad).reduce(BigDecimal.ZERO, BigDecimal::add) : null,
                    unaUnidad ? primero.unidad() : null, nivel);
            avisos++;
        }
        return avisos;
    }
}
