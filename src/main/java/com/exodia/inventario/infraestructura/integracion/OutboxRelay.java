package com.exodia.inventario.infraestructura.integracion;

import com.exodia.inventario.domain.modelo.integracion.EventoOutbox;

public interface OutboxRelay {
    String publicar(EventoOutbox evento);
}
