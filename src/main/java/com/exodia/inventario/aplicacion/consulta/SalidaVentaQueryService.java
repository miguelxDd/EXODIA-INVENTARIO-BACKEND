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
    private final RutasLegibles rutas;

    @Transactional(readOnly = true)
    public SalidaVentaResponse consultar(long empresa, long venta) {
        var partes = jdbc.query("""
                WITH salida AS (
                    SELECT origen, origen_id FROM inv_salidas_venta WHERE empresa_id = ? AND venta_id = ?
                ), detalle AS (
                    SELECT p.producto_id, p.unidad_id, COALESCE(a.contenedor_id, p.contenedor_id) AS contenedor_id,
                           COALESCE(a.cantidad_pickeada, p.cantidad_pickeada) AS cantidad
                    FROM salida s JOIN inv_picking_lineas p ON p.orden_picking_id = s.origen_id
                    LEFT JOIN inv_picking_linea_asignaciones a ON a.picking_linea_id = p.id
                    WHERE s.origen = 'inv_ordenes_picking'
                    UNION ALL
                    SELECT o.producto_id, a.unidad_id, a.contenedor_id, -a.cantidad_ajuste
                    FROM salida s JOIN inv_ajuste_lineas a ON a.ajuste_id = s.origen_id
                    JOIN inv_operaciones o ON o.id = a.operacion_id
                    WHERE s.origen = 'inv_ajustes' AND o.empresa_id = ?
                )
                SELECT d.producto_id, d.unidad_id, c.id, c.codigo_barras, c.numero_lote, c.fecha_vencimiento,
                       u.id, u.codigo, SUM(d.cantidad)
                FROM detalle d
                LEFT JOIN inv_contenedores c ON c.id = d.contenedor_id
                LEFT JOIN inv_ubicaciones u ON u.id = c.ubicacion_id
                GROUP BY d.producto_id, d.unidad_id, c.id, c.codigo_barras, c.numero_lote, c.fecha_vencimiento,
                         u.id, u.codigo
                HAVING SUM(d.cantidad) <> 0 ORDER BY d.producto_id, d.unidad_id, c.id
                """, (rs, i) -> new Parte(rs.getLong(1), rs.getLong(2),
                        rs.getObject(3) == null ? null : new SalidaVentaResponse.Contenedor(rs.getLong(3),
                                rs.getString(4), rs.getString(5), rs.getObject(6, java.time.LocalDate.class),
                                rs.getLong(7), rs.getString(8), rs.getBigDecimal(9), null),
                        rs.getBigDecimal(9)),
                empresa, venta, empresa);
        var porUbicacion = rutas.de(partes.stream().map(Parte::contenedor).filter(java.util.Objects::nonNull)
                .map(SalidaVentaResponse.Contenedor::ubicacionId).toList());
        var lineas = partes.stream()
                .collect(java.util.stream.Collectors.groupingBy(p -> java.util.List.of(p.productoId(), p.unidadId()),
                        java.util.LinkedHashMap::new, java.util.stream.Collectors.toList()))
                .values().stream()
                .map(grupo -> new SalidaVentaResponse.Linea(grupo.getFirst().productoId(), grupo.getFirst().unidadId(),
                        grupo.stream().map(Parte::cantidad).reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add),
                        grupo.stream().map(Parte::contenedor).filter(java.util.Objects::nonNull)
                                .map(c -> c.conRuta(porUbicacion.get(c.ubicacionId()))).toList()))
                .toList();
        if (lineas.isEmpty()) throw new EntidadNoEncontradaException("Salida de venta", venta);
        return new SalidaVentaResponse(empresa, venta, lineas);
    }

    private record Parte(long productoId, long unidadId, SalidaVentaResponse.Contenedor contenedor,
                         java.math.BigDecimal cantidad) {
    }
}
