package com.exodia.inventario.infraestructura.listener;

import com.exodia.inventario.domain.enums.EstadoSucursal;
import com.exodia.inventario.domain.vo.Sucursal;
import com.exodia.inventario.repository.integracion.SucursalProyeccionRepository;
import com.exodia.mensajeria.EventoIntegracion;
import com.exodia.mensajeria.exception.EventoRechazadoException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Solo adelanta el refresco de la proyección: sin RabbitMQ la mantiene el canal. */
@Component
@RequiredArgsConstructor
public class SucursalEventListener implements ManejadorEventos {

    private static final String PREFIJO = "configuracion.sucursal.";

    private final SucursalProyeccionRepository proyeccion;

    @Override
    public String prefijo() {
        return PREFIJO;
    }

    @Override
    public void procesar(EventoIntegracion evento) {
        if (!evento.tipo().startsWith(PREFIJO)) return;
        var datos = evento.datos();
        if (!(datos.get("sucursalId") instanceof Number id && datos.get("codigo") instanceof String codigo
                && datos.get("nombre") instanceof String nombre && datos.get("esCasaMatriz") instanceof Boolean matriz
                && datos.get("activa") instanceof Boolean activa)) {
            throw new EventoRechazadoException("Evento de sucursal incompleto");
        }
        proyeccion.guardar(evento.empresaId(), new Sucursal(id.longValue(), codigo, nombre, matriz,
                activa ? EstadoSucursal.ACTIVA : EstadoSucursal.INACTIVA, evento.version()));
    }
}
