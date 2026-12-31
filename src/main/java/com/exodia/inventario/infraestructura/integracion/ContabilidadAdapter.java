package com.exodia.inventario.infraestructura.integracion;

import java.math.BigDecimal;

public interface ContabilidadAdapter {

    void notificarMovimientoInventario(MovimientoContable movimiento);

    record MovimientoContable(
            Long empresaId,
            String tipoMovimiento,
            Long referenciaId,
            BigDecimal monto,
            String descripcion
    ) {}
}
