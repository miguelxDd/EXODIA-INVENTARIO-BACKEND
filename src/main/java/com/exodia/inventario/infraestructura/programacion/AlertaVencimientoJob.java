package com.exodia.inventario.infraestructura.programacion;

import com.exodia.inventario.aplicacion.comando.AvisoLotesPorVencer;
import com.exodia.inventario.aplicacion.consulta.ConciliacionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class AlertaVencimientoJob {

    private final ConciliacionService empresas;
    private final AvisoLotesPorVencer avisos;

    @Scheduled(cron = "0 0 6 * * ?", zone = "America/El_Salvador")
    public void verificarVencimientos() {
        for (Long empresaId : empresas.empresasActivas()) {
            try {
                int anotados = avisos.avisar(empresaId);
                if (anotados > 0) log.info("Empresa {}: {} avisos de lotes por vencer", empresaId, anotados);
            } catch (RuntimeException e) {
                log.error("No se pudieron avisar los vencimientos de la empresa {}", empresaId, e);
            }
        }
    }
}
