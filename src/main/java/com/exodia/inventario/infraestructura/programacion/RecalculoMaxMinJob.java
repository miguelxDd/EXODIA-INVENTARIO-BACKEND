package com.exodia.inventario.infraestructura.programacion;

import com.exodia.inventario.aplicacion.comando.RecalculoMaximoMinimo;
import com.exodia.inventario.repository.extension.MaximoMinimoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class RecalculoMaxMinJob {

    private final MaximoMinimoRepository maximoMinimoRepository;
    private final RecalculoMaximoMinimo recalculo;

    @Scheduled(cron = "0 0 2 * * ?")
    public void recalcularStockMaxMin() {
        log.info("Iniciando recalculo nocturno de maximos/minimos");
        for (Long empresaId : maximoMinimoRepository.empresasConReglas()) {
            recalculo.recalcular(empresaId, null, null, true);
        }
    }
}
