package com.exodia.inventario.infraestructura.programacion;

import com.exodia.inventario.domain.modelo.integracion.EventoOutbox;
import com.exodia.inventario.infraestructura.integracion.OutboxRelay;
import com.exodia.inventario.infraestructura.integracion.OutboxService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name = "inventario.outbox.enabled", havingValue = "true")
@RequiredArgsConstructor
@Slf4j
public class OutboxDispatchJob {

    private final OutboxService outboxService;
    private final OutboxRelay outboxRelay;

    @Value("${inventario.outbox.max-intentos:5}")
    private int maxIntentos;

    @Scheduled(fixedDelayString = "${inventario.outbox.intervalo-ms:3000}")
    @Transactional
    public void publicarPendientes() {
        List<EventoOutbox> pendientes = outboxService.obtenerPendientesOReintentables(maxIntentos);
        if (pendientes.isEmpty()) {
            return;
        }

        for (EventoOutbox eventoOutbox : pendientes) {
            String acuse;
            try {
                acuse = outboxRelay.publicar(eventoOutbox);
                if (!eventoOutbox.referenciaEntrega().equals(acuse)) {
                    throw new IllegalStateException("El acuse no corresponde al evento");
                }
            } catch (RuntimeException e) {
                log.error("Error de entrega del evento {}", eventoOutbox.getId());
                outboxService.marcarFallido(eventoOutbox.getId(), e);
                continue;
            }
            outboxService.marcarPublicado(eventoOutbox.getId(), acuse);
        }
    }
}
