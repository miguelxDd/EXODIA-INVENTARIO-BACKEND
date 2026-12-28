package com.exodia.inventario.aplicacion.comando.origen;

import com.exodia.inventario.domain.enums.TipoRecepcion;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.infraestructura.integracion.ProduccionAdapter;
import com.exodia.inventario.interfaz.dto.request.CrearRecepcionRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class OrigenProduccion implements OrigenRecepcion {
    private final ProduccionAdapter produccion;

    @Override
    public TipoRecepcion tipo() {
        return TipoRecepcion.PRODUCCION;
    }

    @Override
    public Preparacion preparar(Long empresaId, CrearRecepcionRequest request) {
        if (request.referenciaOrigenId() == null) {
            throw new OperacionInvalidaException("Recepción tipo PRODUCCION requiere referenciaOrigenId");
        }
        produccion.validarIngresoProduccion(empresaId, request.referenciaOrigenId(),
                request.lineas().stream()
                        .map(l -> new ProduccionAdapter.LineaProduccion(l.productoId(), l.unidadId(), l.cantidad()))
                        .toList());
        return Preparacion.de(request.proveedorId());
    }
}
