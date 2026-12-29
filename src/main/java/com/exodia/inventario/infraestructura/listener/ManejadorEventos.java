package com.exodia.inventario.infraestructura.listener;

import com.exodia.mensajeria.EventoIntegracion;

public interface ManejadorEventos {

    /** Comienzo del tipo de los eventos que atiende. */
    String prefijo();

    void procesar(EventoIntegracion evento);
}
