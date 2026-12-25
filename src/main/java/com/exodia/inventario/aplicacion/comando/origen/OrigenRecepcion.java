package com.exodia.inventario.aplicacion.comando.origen;

import com.exodia.inventario.domain.enums.TipoOperacionCodigo;
import com.exodia.inventario.domain.enums.TipoRecepcion;
import com.exodia.inventario.interfaz.dto.request.CrearRecepcionRequest;

/**
 * Documento de origen de una recepción. {@code preparar} valida antes de crear stock y resuelve el
 * proveedor; {@code confirmar} registra el efecto en el sistema de origen al final de la transacción.
 */
public interface OrigenRecepcion {

    TipoRecepcion tipo();

    default TipoOperacionCodigo tipoOperacion() {
        return TipoOperacionCodigo.RECEPCION;
    }

    default Long preparar(Long empresaId, CrearRecepcionRequest request) {
        return request.proveedorId();
    }

    default void confirmar(Long empresaId, String claveComando, CrearRecepcionRequest request, Long proveedorId) {
    }
}
