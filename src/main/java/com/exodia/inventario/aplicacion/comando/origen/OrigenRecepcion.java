package com.exodia.inventario.aplicacion.comando.origen;

import com.exodia.inventario.domain.enums.TipoOperacionCodigo;
import com.exodia.inventario.domain.enums.TipoRecepcion;
import com.exodia.inventario.interfaz.dto.request.CrearRecepcionRequest;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Documento de origen de una recepción. {@code preparar} valida antes de crear stock y resuelve el
 * proveedor; {@code confirmar} registra el efecto en el sistema de origen cuando todas las líneas ya pasaron
 * sus validaciones y antes de valorizarlas.
 */
public interface OrigenRecepcion {

    TipoRecepcion tipo();

    default TipoOperacionCodigo tipoOperacion() {
        return TipoOperacionCodigo.RECEPCION;
    }

    /** Ajusta las líneas antes de validarlas, sin cambiar lo que dijo el usuario en la huella del comando. */
    default CrearRecepcionRequest normalizar(Long empresaId, CrearRecepcionRequest request) {
        return request;
    }

    default Preparacion preparar(Long empresaId, CrearRecepcionRequest request) {
        return Preparacion.de(request.proveedorId());
    }

    /** Devuelve el importe de entrada por producto cuando lo fija el origen; vacío si lo pone el precio. */
    default Map<Long, BigDecimal> confirmar(Long empresaId, String claveComando, CrearRecepcionRequest request,
                                            Long proveedorId) {
        return Map.of();
    }

    /**
     * Proveedor o cliente del documento y costo que fija el origen por producto.
     * Con {@code costoObligatorio} el precio escrito en la línea no lo sustituye.
     */
    record Preparacion(Long proveedorId, Long clienteId, Map<Long, BigDecimal> costos, boolean costoObligatorio) {
        public static Preparacion de(Long proveedorId) {
            return new Preparacion(proveedorId, null, Map.of(), false);
        }
    }
}
