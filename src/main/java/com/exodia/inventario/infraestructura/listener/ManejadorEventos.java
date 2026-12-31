package com.exodia.inventario.infraestructura.listener;

import com.exodia.mensajeria.EventoIntegracion;

public interface ManejadorEventos {

    String prefijo();

    void procesar(EventoIntegracion evento);
}
