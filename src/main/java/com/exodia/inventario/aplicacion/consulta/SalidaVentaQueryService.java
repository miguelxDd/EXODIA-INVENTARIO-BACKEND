package com.exodia.inventario.aplicacion.consulta;

import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.interfaz.dto.response.SalidaVentaResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SalidaVentaQueryService {
    private final JdbcTemplate jdbc;

    @Transactional(readOnly = true)
    public SalidaVentaResponse consultar(long empresa, long venta) {
        var lineas = jdbc.query("""
                WITH salida AS (
                    SELECT origen, origen_id FROM inv_salidas_venta WHERE empresa_id = ? AND venta_id = ?
                ), detalle AS (
                    SELECT p.producto_id, p.unidad_id, p.cantidad_pickeada AS cantidad
                    FROM salida s JOIN inv_picking_lineas p ON p.orden_picking_id = s.origen_id
                    WHERE s.origen = 'inv_ordenes_picking'
                    UNION ALL
                    SELECT c.producto_id, c.unidad_id, -a.cantidad_ajuste
                    FROM salida s JOIN inv_ajuste_lineas a ON a.ajuste_id = s.origen_id
                    JOIN inv_contenedores c ON c.id = a.contenedor_id
                    WHERE s.origen = 'inv_ajustes' AND c.empresa_id = ?
                )
                SELECT producto_id, unidad_id, SUM(cantidad) FROM detalle
                GROUP BY producto_id, unidad_id ORDER BY producto_id, unidad_id
                """, (rs, i) -> new SalidaVentaResponse.Linea(rs.getLong(1), rs.getLong(2), rs.getBigDecimal(3)),
                empresa, venta, empresa);
        if (lineas.isEmpty()) throw new EntidadNoEncontradaException("Salida de venta", venta);
        return new SalidaVentaResponse(empresa, venta, lineas);
    }
}
