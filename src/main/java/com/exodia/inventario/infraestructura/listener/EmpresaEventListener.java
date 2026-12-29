package com.exodia.inventario.infraestructura.listener;

import com.exodia.inventario.aplicacion.comando.EmpresaInventario;
import com.exodia.mensajeria.EventoIntegracion;
import com.exodia.mensajeria.exception.EventoRechazadoException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Set;

/** Nombre y estado de la empresa local; la creada se proyecta en su primera petición. */
@Component
@RequiredArgsConstructor
public class EmpresaEventListener implements ManejadorEventos {

    private static final Set<String> ATENDIDOS = Set.of("configuracion.empresa.actualizada",
            "configuracion.empresa.desactivada", "configuracion.empresa.reactivada");

    private final EmpresaInventario empresas;

    @Override
    public String prefijo() {
        return "configuracion.empresa.";
    }

    @Override
    public void procesar(EventoIntegracion evento) {
        if (!ATENDIDOS.contains(evento.tipo())) return;
        var datos = evento.datos();
        if (!(datos.get("razonSocial") instanceof String nombre && !nombre.isBlank()
                && datos.get("activa") instanceof Boolean activa)) {
            throw new EventoRechazadoException("Evento de empresa incompleto");
        }
        empresas.actualizar(evento.empresaId(), nombre, activa, evento.version());
    }
}
