package com.exodia.inventario.aplicacion.consulta;

import com.exodia.inventario.interfaz.dto.response.OperacionResponse;
import com.exodia.inventario.interfaz.dto.response.ProductoBodegaStockResponse;
import com.exodia.inventario.repository.costeo.CostoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Añade el costo fijado en cada movimiento a las consultas de kardex y existencias. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CostoQueryService {

    private final CostoRepository costos;

    public List<OperacionResponse> valorizar(Long empresaId, List<OperacionResponse> operaciones) {
        var mapa = costos.porOperaciones(empresaId, operaciones.stream().map(OperacionResponse::id).toList());
        return operaciones.stream().map(o -> {
            var costo = mapa.get(o.id());
            return costo == null ? o : o.conCosto(costo.costoUnitario(), costo.importe());
        }).toList();
    }

    public List<ProductoBodegaStockResponse> conCostoPromedio(Long empresaId, List<ProductoBodegaStockResponse> filas) {
        var mapa = costos.costosVigentes(empresaId,
                filas.stream().map(ProductoBodegaStockResponse::productoId).distinct().toList());
        return filas.stream().map(f -> f.conCosto(mapa.get(f.productoId()))).toList();
    }
}
