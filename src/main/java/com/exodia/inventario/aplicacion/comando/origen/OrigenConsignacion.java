package com.exodia.inventario.aplicacion.comando.origen;

import com.exodia.inventario.domain.enums.TipoRecepcion;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.interfaz.dto.request.CrearRecepcionRequest;
import org.springframework.stereotype.Component;

@Component
public class OrigenConsignacion implements OrigenRecepcion {

    @Override
    public TipoRecepcion tipo() {
        return TipoRecepcion.CONSIGNACION;
    }

    @Override
    public Preparacion preparar(Long empresaId, CrearRecepcionRequest request) {
        Long proveedor = request.proveedorId();
        if (proveedor == null) {
            throw new OperacionInvalidaException("La consignación exige el proveedor dueño de la mercadería");
        }
        for (var linea : request.lineas()) {
            if (linea.proveedorId() != null && !linea.proveedorId().equals(proveedor)) {
                throw new OperacionInvalidaException("Una entrada en consignación es de un solo proveedor");
            }
            if (linea.precioUnitario() != null && linea.precioUnitario().signum() != 0) {
                throw new OperacionInvalidaException("Lo consignado no lleva precio: se fija al liquidar");
            }
            if (linea.cantidadMerma() != null || Boolean.TRUE.equals(linea.aplicarMermaSugerida())) {
                throw new OperacionInvalidaException("La consignación no se recibe con merma: reciba lo que está en buen estado");
            }
        }
        return Preparacion.de(proveedor);
    }
}
