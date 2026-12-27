package com.exodia.inventario.aplicacion.comando.ingreso;

import com.exodia.inventario.domain.enums.EstadoContenedorCodigo;
import com.exodia.inventario.domain.enums.EstadoLote;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.domain.politica.almacen.PoliticaZonas;
import com.exodia.inventario.exception.UbicacionNoAdmiteException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ReglaStockCuarentenado implements ReglaIngreso {

    private final PoliticaZonas zonas;

    @Override
    public void exigir(Ingreso ingreso) {
        var destino = ingreso.destino();
        if (destino == null || !enCuarentena(ingreso.contenedor())
                || Boolean.TRUE.equals(destino.getPermiteCuarentena())
                || zonas.de(destino.getTipoZona()).exigeMotivo()) {
            return;
        }
        throw new UbicacionNoAdmiteException("El contenedor " + ingreso.contenedor().getCodigoBarras()
                + " está en cuarentena y la ubicación " + destino.getCodigo() + " no la admite");
    }

    private static boolean enCuarentena(Contenedor contenedor) {
        return contenedor.getLote() != null && contenedor.getLote().getEstado() == EstadoLote.CUARENTENA
                || contenedor.getEstado() != null
                && EstadoContenedorCodigo.CUARENTENA.getCodigo().equals(contenedor.getEstado().getCodigo());
    }
}
