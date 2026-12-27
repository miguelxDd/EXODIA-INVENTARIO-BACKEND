package com.exodia.inventario.interfaz.dto.response;

import java.util.List;

public record UsoSucursalResponse(List<BodegaEnUso> bodegasActivas) {

    public record BodegaEnUso(String codigo, String nombre) {}
}
