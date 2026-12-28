package com.exodia.inventario.interfaz.mapper;

import com.exodia.inventario.interfaz.dto.response.ExistenciaCorteResponse;
import com.exodia.inventario.interfaz.dto.response.InventarioFisicoResponse;
import com.exodia.inventario.interfaz.dto.response.RegistroControlResponse;
import com.exodia.inventario.repository.projection.ExistenciaCorte;
import com.exodia.inventario.repository.projection.MovimientoRegistro;
import org.mapstruct.Mapper;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Mapper(componentModel = "spring")
public interface RegistroControlMapper {

    RegistroControlResponse toResponse(MovimientoRegistro movimiento);

    default ExistenciaCorteResponse toCorte(ExistenciaCorte e) {
        return new ExistenciaCorteResponse(e.productoId(), e.unidadId(), e.cantidad(), e.costoUnitario(),
                total(e.cantidad(), e.costoUnitario()), e.enTransito(), e.bodegaId());
    }

    default InventarioFisicoResponse toFisico(ExistenciaCorte e, String origen, Long cierreId) {
        return new InventarioFisicoResponse(e.productoId(), e.unidadId(), e.cantidad(), e.costoUnitario(),
                total(e.cantidad(), e.costoUnitario()), origen, cierreId);
    }

    static BigDecimal total(BigDecimal cantidad, BigDecimal costo) {
        return cantidad.multiply(costo).setScale(2, RoundingMode.HALF_UP);
    }
}
