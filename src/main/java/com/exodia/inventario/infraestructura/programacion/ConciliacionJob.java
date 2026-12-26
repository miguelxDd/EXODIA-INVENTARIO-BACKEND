package com.exodia.inventario.infraestructura.programacion;

import com.exodia.inventario.aplicacion.consulta.ConciliacionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "inventario.conciliacion.enabled", havingValue = "true")
@RequiredArgsConstructor
@Slf4j
public class ConciliacionJob {

    private final ConciliacionService conciliacion;

    @Scheduled(cron = "${inventario.conciliacion.cron:0 30 2 * * *}")
    public void conciliar() {
        for (Long empresaId : conciliacion.empresasActivas()) {
            try {
                var resultado = conciliacion.conciliarYRegistrar(empresaId);
                if (!resultado.cuadra()) {
                    log.warn("Empresa {}: {} diferencias de cuadre", empresaId, resultado.totalDiferencias());
                }
            } catch (RuntimeException e) {
                log.error("No se pudo conciliar la empresa {}", empresaId, e);
            }
        }
    }
}
