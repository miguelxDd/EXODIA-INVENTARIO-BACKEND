package com.exodia.inventario.aplicacion.comando.ingreso;

import com.exodia.inventario.aplicacion.comando.consignacion.PoliticaPropiedad;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ReglaPropiedad implements ReglaIngreso {

    private final PoliticaPropiedad propiedad;

    @Override
    public void exigir(Ingreso ingreso) {
        var destino = ingreso.destino() == null ? null : ingreso.destino().getBodega();
        // Moverse dentro de la misma bodega no cambia quién comparte con quién.
        if (destino == null || ingreso.origen() != null
                && ingreso.origen().getBodega().getId().equals(destino.getId())) return;
        propiedad.exigir(ingreso.contenedor(), destino);
    }
}
