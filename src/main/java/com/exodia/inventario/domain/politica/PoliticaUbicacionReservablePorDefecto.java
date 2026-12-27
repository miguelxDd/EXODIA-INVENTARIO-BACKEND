package com.exodia.inventario.domain.politica;

import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;
import com.exodia.inventario.domain.politica.almacen.PoliticaZonas;
import lombok.RequiredArgsConstructor;

import java.util.Optional;

@RequiredArgsConstructor
public class PoliticaUbicacionReservablePorDefecto implements PoliticaUbicacionReservable {

    private final PoliticaZonas zonas;

    @Override
    public Optional<String> impedimento(Ubicacion ubicacion) {
        if (ubicacion == null) {
            return Optional.empty();
        }
        if (Boolean.FALSE.equals(ubicacion.getPermiteReserva())) {
            return Optional.of("la ubicación " + ubicacion.getCodigo() + " no permite reservas");
        }
        var zona = zonas.de(ubicacion.getTipoZona());
        return zona.reserva() ? Optional.empty()
                : Optional.of("está en zona de " + zona.nombre().toLowerCase() + " (ubicación " + ubicacion.getCodigo() + ")");
    }
}
