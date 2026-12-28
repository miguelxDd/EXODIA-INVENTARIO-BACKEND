package com.exodia.inventario.domain.politica;

import com.exodia.inventario.domain.politica.almacen.MatrizZonas;
import com.exodia.inventario.domain.politica.almacen.PoliticaZonas;
import com.exodia.inventario.domain.enums.TipoUbicacion;
import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;

import java.util.Optional;

public class PoliticaUbicacionDespachablePorDefecto implements PoliticaUbicacionDespachable {

    private final PoliticaZonas zonas;

    public PoliticaUbicacionDespachablePorDefecto() {
        this(new MatrizZonas());
    }

    public PoliticaUbicacionDespachablePorDefecto(PoliticaZonas zonas) {
        this.zonas = zonas;
    }

    @Override
    public Optional<String> impedimento(Contenedor contenedor) {
        Ubicacion ubicacion = contenedor.getUbicacion();
        if (ubicacion == null) {
            return Optional.empty();
        }
        Ubicacion standby = contenedor.getBodega().getUbicacionStandby();
        if (ubicacion.getTipoUbicacion() == TipoUbicacion.STANDBY
                || standby != null && standby.getId().equals(ubicacion.getId())) {
            return Optional.of("está en standby (ubicación " + ubicacion.getCodigo() + ")");
        }
        if (Boolean.FALSE.equals(ubicacion.getPermitePicking())) {
            return Optional.of("la ubicacion " + ubicacion.getCodigo() + " no permite picking");
        }
        var zona = zonas.de(ubicacion.getTipoZona());
        if (!zona.despacha()) {
            return Optional.of("esta en zona de " + zona.nombre().toLowerCase() + " (ubicacion " + ubicacion.getCodigo() + ")");
        }
        return Optional.empty();
    }
}
