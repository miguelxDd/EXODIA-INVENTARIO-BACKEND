package com.exodia.inventario.infraestructura.programacion;

import com.exodia.inventario.aplicacion.comando.AvisoLotesPorVencer;
import com.exodia.inventario.aplicacion.consulta.ConciliacionService;
import com.exodia.inventario.infraestructura.integracion.CompletadorFichas;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

// Sin mensajería no se anotan avisos: al activarla llegarían ya viejos.
@Component
@ConditionalOnProperty(name = "exodia.mensajeria.enabled", havingValue = "true")
@RequiredArgsConstructor
@Slf4j
public class AlertaVencimientoJob {

    private final ConciliacionService empresas;
    private final AvisoLotesPorVencer avisos;
    private final CompletadorFichas fichas;

    @Scheduled(cron = "0 0 6 * * ?", zone = "America/El_Salvador")
    public void verificarVencimientos() {
        for (Long empresaId : empresas.empresasActivas()) {
            try {
                fichas.completar(empresaId);
                int anotados = avisos.avisar(empresaId);
                if (anotados > 0) log.info("Empresa {}: {} avisos de lotes por vencer", empresaId, anotados);
            } catch (RuntimeException e) {
                log.error("No se pudieron avisar los vencimientos de la empresa {}", empresaId, e);
            }
        }
    }
}
