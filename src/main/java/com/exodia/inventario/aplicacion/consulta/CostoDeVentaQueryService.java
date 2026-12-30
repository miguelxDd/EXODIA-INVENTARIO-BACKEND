package com.exodia.inventario.aplicacion.consulta;

import com.exodia.inventario.interfaz.dto.response.CostoDeVentaResponse;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Con qué costo salió cada producto de una venta, para medir su rentabilidad fuera de Inventario. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CostoDeVentaQueryService {
    private final JdbcTemplate jdbc;

    public List<CostoDeVentaResponse> deVentas(long empresaId, List<Long> ventaIds) {
        var parametros = new ArrayList<Object>(ventaIds);
        parametros.addFirst(empresaId);
        return jdbc.query("""
                SELECT o.referencia_id, c.producto_id, -SUM(c.importe), -SUM(c.cantidad)
                FROM inv_costos_operacion c JOIN inv_operaciones o ON o.id = c.operacion_id
                WHERE c.empresa_id = ? AND o.tipo_referencia = 'VENTA' AND NOT c.interno AND o.referencia_id IN (%s)
                GROUP BY o.referencia_id, c.producto_id ORDER BY 1, 2
                """.formatted(String.join(",", Collections.nCopies(ventaIds.size(), "?"))),
                (f, i) -> new CostoDeVentaResponse(f.getLong(1), f.getLong(2), f.getBigDecimal(3), f.getBigDecimal(4)),
                parametros.toArray());
    }
}
