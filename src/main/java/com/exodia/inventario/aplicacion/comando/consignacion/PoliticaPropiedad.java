package com.exodia.inventario.aplicacion.comando.consignacion;

import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.exception.OperacionInvalidaException;
import org.springframework.stereotype.Component;

/** Lo propio y lo consignado no comparten bodega. */
@Component
public class PoliticaPropiedad {

    public void exigir(Contenedor contenedor, Bodega destino) {
        boolean consignado = contenedor.getConsignanteId() != null;
        if (consignado == Boolean.TRUE.equals(destino.getEsConsignacion())) return;
        throw new OperacionInvalidaException(consignado
                ? "La mercadería en consignación solo puede estar en una bodega de consignación"
                : "La bodega " + destino.getCodigo() + " es de consignación: no admite mercadería propia");
    }
}
