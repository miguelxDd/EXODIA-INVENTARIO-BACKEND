package com.exodia.inventario.aplicacion.comando.impl;

import com.exodia.inventario.aplicacion.comando.InicializadorBodega;
import com.exodia.inventario.domain.enums.TipoUbicacion;
import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;
import com.exodia.inventario.repository.catalogo.UbicacionRepository;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class InicializadorBodegaPorDefecto implements InicializadorBodega {

    private final UbicacionRepository ubicaciones;

    @Override
    public void inicializar(Bodega bodega) {
        bodega.setUbicacionStandby(crear(bodega, "STANDBY", "Standby", TipoUbicacion.STANDBY));
        if (Boolean.TRUE.equals(bodega.getEsProductoTerminado())) {
            crear(bodega, "TEMPORAL-PT", "Temporal de producto terminado", TipoUbicacion.TEMPORAL);
        } else {
            crear(bodega, "TEMPORAL", "Temporal", TipoUbicacion.TEMPORAL);
        }
    }

    private Ubicacion crear(Bodega bodega, String codigo, String nombre, TipoUbicacion tipo) {
        return ubicaciones.save(Ubicacion.builder()
                .bodega(bodega)
                .codigo(codigo)
                .nombre(nombre)
                .tipoUbicacion(tipo)
                .permitePicking(false)
                .permiteReserva(false)
                .build());
    }
}
