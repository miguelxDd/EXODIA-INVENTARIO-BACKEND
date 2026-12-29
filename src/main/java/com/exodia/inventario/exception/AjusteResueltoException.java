package com.exodia.inventario.exception;

import com.exodia.inventario.domain.enums.EstadoAjuste;

public class AjusteResueltoException extends InventarioException {

    public AjusteResueltoException(EstadoAjuste estado) {
        super("INV-053", 409, "El ajuste no está pendiente de aprobación: está " + estado);
    }
}
