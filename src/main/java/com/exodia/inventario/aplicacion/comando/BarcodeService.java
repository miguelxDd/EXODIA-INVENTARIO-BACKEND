package com.exodia.inventario.aplicacion.comando;

public interface BarcodeService {

    String generarBarcode(Long empresaId);

    String generarBarcode(Long empresaId, String prefijo);

    boolean existeBarcode(Long empresaId, String codigoBarras);
}
