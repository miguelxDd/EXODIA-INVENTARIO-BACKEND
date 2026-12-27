package com.exodia.inventario.domain.vo;

import com.exodia.inventario.domain.enums.EstadoSucursal;

public record Sucursal(Long id, String codigo, String nombre, boolean esCasaMatriz, EstadoSucursal estado,
                       long version) {

    public boolean activa() {
        return estado == EstadoSucursal.ACTIVA;
    }
}
