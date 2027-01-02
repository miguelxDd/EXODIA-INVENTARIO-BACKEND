package com.exodia.inventario.aplicacion.comando.origen;

import com.exodia.inventario.domain.enums.TipoOperacionCodigo;
import com.exodia.inventario.domain.enums.TipoRecepcion;
import com.exodia.inventario.domain.modelo.contenedor.Operacion;
import com.exodia.inventario.interfaz.dto.request.CrearRecepcionRequest;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;

/** {@code confirmar} va tras validar todas las líneas y antes de valorizarlas. */
public interface OrigenRecepcion {

    TipoRecepcion tipo();

    default TipoOperacionCodigo tipoOperacion() {
        return TipoOperacionCodigo.RECEPCION;
    }

    default CrearRecepcionRequest normalizar(Long empresaId, CrearRecepcionRequest request) {
        return request;
    }

    default Preparacion preparar(Long empresaId, CrearRecepcionRequest request) {
        return Preparacion.de(request.proveedorId());
    }

    default Map<Long, BigDecimal> confirmar(Long empresaId, String claveComando, CrearRecepcionRequest request,
                                            Long proveedorId) {
        return Map.of();
    }

    /** Tras anotar cada línea en el kardex. */
    default void alIngresar(Long empresaId, Operacion operacion, CrearRecepcionRequest request) {
    }

    /** Con {@code costoObligatorio} el precio escrito en la línea no sustituye al costo del origen. */
    record Preparacion(Long proveedorId, Long clienteId, Map<Long, BigDecimal> costos, boolean costoObligatorio,
                       Set<Long> enCuarentena, Map<Long, Long> consignantes) {
        public Preparacion(Long proveedorId, Long clienteId, Map<Long, BigDecimal> costos, boolean costoObligatorio,
                           Set<Long> enCuarentena) {
            this(proveedorId, clienteId, costos, costoObligatorio, enCuarentena, Map.of());
        }

        public Preparacion(Long proveedorId, Long clienteId, Map<Long, BigDecimal> costos, boolean costoObligatorio) {
            this(proveedorId, clienteId, costos, costoObligatorio, Set.of());
        }

        public static Preparacion de(Long proveedorId) {
            return new Preparacion(proveedorId, null, Map.of(), false);
        }
    }
}
