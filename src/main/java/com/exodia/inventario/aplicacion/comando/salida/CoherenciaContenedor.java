package com.exodia.inventario.aplicacion.comando.salida;

import com.exodia.inventario.aplicacion.consulta.Rotulos;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.exception.OperacionInvalidaException;

/** El contenedor que pide una línea de venta tiene que ser de su bodega, su producto y su unidad. */
public final class CoherenciaContenedor {

    private CoherenciaContenedor() {
    }

    public static void exigir(Contenedor contenedor, Long empresaId, Long bodegaId, Long productoId, Long unidadId,
                              String unidadPedida, Rotulos rotulos) {
        String codigo = "El contenedor " + contenedor.getCodigoBarras();
        if (!contenedor.getEmpresa().getId().equals(empresaId)) {
            throw new OperacionInvalidaException(codigo + " no pertenece a la empresa");
        }
        if (!contenedor.getBodega().getId().equals(bodegaId)) {
            throw new OperacionInvalidaException(codigo + " está en la bodega " + contenedor.getBodega().getCodigo()
                    + ", no en la de la venta");
        }
        if (!contenedor.getProductoId().equals(productoId)) {
            throw new OperacionInvalidaException(codigo + " es del "
                    + rotulos.producto(empresaId, contenedor.getProductoId()) + " y la linea pide "
                    + rotulos.producto(empresaId, productoId));
        }
        if (!contenedor.getUnidad().getId().equals(unidadId)) {
            throw new OperacionInvalidaException(codigo + " del "
                    + rotulos.producto(empresaId, contenedor.getProductoId()) + " esta en " + contenedor.getUnidad().getNombre()
                    + " y la linea pide " + unidadPedida);
        }
    }
}
