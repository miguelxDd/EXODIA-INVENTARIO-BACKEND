package com.exodia.inventario.domain.vo;

import com.exodia.inventario.domain.enums.Magnitud;

import java.math.BigDecimal;

public record MedidaUnidad(Magnitud magnitud, BigDecimal factorReferencia) {

    public boolean coherente() {
        return magnitud == Magnitud.OTRA ? factorReferencia == null
                : magnitud != null && factorReferencia != null && factorReferencia.signum() > 0;
    }

    public boolean comparableCon(MedidaUnidad otra) {
        return magnitud != Magnitud.OTRA && magnitud == otra.magnitud;
    }
}
