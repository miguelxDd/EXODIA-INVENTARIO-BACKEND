package com.exodia.inventario.domain.vo;


public record DatosUnidad(String codigo, String nombre, String abreviatura, MedidaUnidad medida,
                          int decimales, boolean activo, long version, Integer codigoMh) {

    public boolean valida() {
        return codigo != null && !codigo.isBlank() && codigo.length() <= 20
                && nombre != null && !nombre.isBlank() && nombre.length() <= 100
                && (abreviatura == null || abreviatura.length() <= 10)
                && medida != null && medida.coherente() && decimales >= 0 && decimales <= 6;
    }
}
