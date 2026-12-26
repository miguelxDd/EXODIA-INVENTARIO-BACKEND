package com.exodia.inventario.aplicacion.comando.costeo;

import com.exodia.inventario.domain.enums.OrigenCosto;
import com.exodia.inventario.domain.enums.TipoRecepcion;
import com.exodia.inventario.infraestructura.integracion.TerceroAdapter;
import org.springframework.stereotype.Component;

/** Fuente del costo que pide el art. 142-A (compra local, retaceo u hoja de costo). */
@Component
public class ClasificadorOrigenCosto {

    private static final String EL_SALVADOR = "SV";

    public OrigenCosto clasificar(TipoRecepcion tipo, String tipoDocumento, TerceroAdapter.Tercero proveedor) {
        return switch (tipo) {
            case PRODUCCION -> OrigenCosto.PRODUCCION;
            case SALDO_INICIAL -> OrigenCosto.SALDO_INICIAL;
            case DEVOLUCION -> OrigenCosto.DEVOLUCION;
            default -> "DM".equals(tipoDocumento)
                    || (proveedor != null && proveedor.codigoPais() != null
                    && !EL_SALVADOR.equals(proveedor.codigoPais()))
                    ? OrigenCosto.IMPORTACION : OrigenCosto.COMPRA_LOCAL;
        };
    }
}
