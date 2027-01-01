package com.exodia.inventario.interfaz.mapper;

import com.exodia.inventario.domain.enums.EstadoVencimientoLote;
import com.exodia.inventario.infraestructura.integracion.ProductoAdapter;
import com.exodia.inventario.interfaz.dto.response.ExistenciasPorLoteResponse;
import com.exodia.inventario.repository.projection.ExistenciaLote;
import com.exodia.inventario.repository.projection.TotalExistenciaLote;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

@Component
public class ExistenciasLoteMapper {

    public ExistenciasPorLoteResponse.Fila fila(ExistenciaLote f, ProductoAdapter.Ficha ficha, LocalDate hoy,
                                                int diasAviso) {
        LocalDate vence = f.fechaVencimiento();
        return new ExistenciasPorLoteResponse.Fila(f.loteId(), f.numeroLote(), f.productoId(),
                ficha == null ? null : ficha.sku(), ficha == null ? null : ficha.nombre(), f.bodegaId(),
                f.bodegaNombre(), f.unidadId(), f.unidadNombre(), f.saldo(), f.reservado(), f.disponible(),
                f.valor(), vence, vence == null ? null : ChronoUnit.DAYS.between(hoy, vence),
                EstadoVencimientoLote.de(vence, hoy, diasAviso), f.contenedores(), f.consignado());
    }

    public ExistenciasPorLoteResponse.Total total(TotalExistenciaLote t) {
        return new ExistenciasPorLoteResponse.Total(t.unidadId(), t.unidadNombre(), t.filas(), t.saldo(),
                t.reservado(), t.disponible(), t.valor(), t.consignado());
    }
}
