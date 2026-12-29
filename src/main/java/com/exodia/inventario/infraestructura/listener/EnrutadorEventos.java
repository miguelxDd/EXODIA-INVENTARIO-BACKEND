package com.exodia.inventario.infraestructura.listener;

import com.exodia.mensajeria.ConsumidorEventos;
import com.exodia.mensajeria.EventoIntegracion;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/** La biblioteca admite un solo consumidor por servicio. */
@Component
@RequiredArgsConstructor
public class EnrutadorEventos implements ConsumidorEventos {

    private final List<ManejadorEventos> manejadores;

    @Override
    public void procesar(EventoIntegracion evento) {
        manejadores.stream().filter(m -> evento.tipo().startsWith(m.prefijo())).forEach(m -> m.procesar(evento));
    }
}
