package com.exodia.inventario.infraestructura.integracion;

import java.math.BigDecimal;
import java.util.List;

public interface ProduccionAdapter {

    void validarIngresoProduccion(Long empresaId,
                                  Long ordenProduccionId,
                                  List<LineaProduccion> lineas);

    void validarConsumoProduccion(Long empresaId,
                                  Long ordenProduccionId,
                                  List<LineaProduccion> lineas);

    record LineaProduccion(
            Long productoId,
            Long unidadId,
            BigDecimal cantidad
    ) {}
}
