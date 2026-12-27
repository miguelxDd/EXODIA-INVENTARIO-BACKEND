package com.exodia.inventario.aplicacion.comando.almacen;

import com.exodia.inventario.domain.enums.TipoZona;
import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;
import com.exodia.inventario.domain.politica.almacen.PoliticaZonas;
import com.exodia.inventario.exception.EnUsoException;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Cambiar la zona no puede saltarse las reglas de mover el stock ni dejar reservas sin poder surtirse. */
@Component
@RequiredArgsConstructor
public class CambioDeZona {

    private final ContenedorRepository contenedores;
    private final PoliticaZonas zonas;

    public void exigirPosible(Ubicacion ubicacion, TipoZona nueva) {
        boolean cuarentena = zonas.de(ubicacion.getTipoZona()).exigeMotivo() || zonas.de(nueva).exigeMotivo();
        if (cuarentena && contenedores.contarConStockEnUbicacion(ubicacion.getId(), -1L) > 0) {
            throw new EnUsoException("La ubicación " + ubicacion.getCodigo()
                    + " tiene existencias: muévelas indicando el motivo antes de cambiar la cuarentena");
        }
        if (!zonas.de(nueva).reserva()) {
            exigirSinReservas(ubicacion);
        }
    }

    public void exigirSinReservas(Ubicacion ubicacion) {
        if (contenedores.contarReservasVivasEnUbicacion(ubicacion.getId()) > 0) {
            throw new EnUsoException("La ubicación " + ubicacion.getCodigo() + " tiene reservas vigentes");
        }
    }
}
