package com.exodia.inventario.repository.existencias;

import java.util.stream.Collectors;
import java.util.Set;
import com.exodia.inventario.interfaz.dto.response.TrazabilidadLoteResponse.Origen;
import com.exodia.inventario.interfaz.dto.response.TrazabilidadLoteResponse.Venta;
import com.exodia.inventario.repository.projection.EntradasSalidas;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class TrazabilidadRepository {

    private final JdbcTemplate jdbc;

    public List<Origen> origen(Long empresaId, Long loteId, Set<Long> bodegas) {
        return jdbc.query("""
                SELECT r.id, r.numero_recepcion, r.tipo_recepcion, r.referencia_origen_id, r.proveedor_id,
                       r.bodega_id, c.id AS contenedor_id, c.codigo_barras, rl.cantidad, rl.unidad_id, r.creado_en
                FROM inv_recepcion_lineas rl
                JOIN inv_recepciones r ON r.id = rl.recepcion_id
                JOIN inv_contenedores c ON c.id = rl.contenedor_id
                WHERE r.empresa_id = ? AND c.lote_id = ?%s
                ORDER BY r.creado_en, rl.id
                """.formatted(en("r.bodega_id", bodegas)), (rs, i) -> {
            String tipo = rs.getString("tipo_recepcion");
            Long referencia = entero(rs, "referencia_origen_id");
            return new Origen(rs.getLong("id"), rs.getString("numero_recepcion"), tipo,
                    "ORDEN_COMPRA".equals(tipo) ? referencia : null, referencia, entero(rs, "proveedor_id"),
                    rs.getLong("bodega_id"), rs.getLong("contenedor_id"), rs.getString("codigo_barras"),
                    rs.getBigDecimal("cantidad"), rs.getLong("unidad_id"),
                    rs.getObject("creado_en", OffsetDateTime.class));
        }, empresaId, loteId);
    }

    /** Las salidas por venta llegan por ajuste de venta o por un picking con referencia VENTA. */
    public List<Venta> ventas(Long empresaId, Long loteId, Set<Long> bodegas) {
        return jdbc.query("""
                SELECT CASE WHEN t.codigo = 'AJUSTE_VENTA' THEN o.referencia_id ELSE p.referencia_id END AS venta_id,
                       CASE WHEN t.codigo = 'AJUSTE_VENTA' THEN o.referencia_linea_id END AS linea_id,
                       t.codigo AS salida,
                       CASE WHEN t.codigo = 'AJUSTE_VENTA' THEN al.ajuste_id ELSE p.id END AS salida_id,
                       o.id AS operacion_id, c.id AS contenedor_id, c.codigo_barras, -o.cantidad AS cantidad,
                       o.fecha_operacion
                FROM inv_operaciones o
                JOIN inv_contenedores c ON c.id = o.contenedor_id
                JOIN inv_tipos_operacion t ON t.id = o.tipo_operacion_id
                LEFT JOIN inv_ajuste_lineas al ON t.codigo = 'AJUSTE_VENTA' AND al.operacion_id = o.id
                LEFT JOIN inv_ordenes_picking p ON t.codigo = 'PICKING' AND p.id = o.referencia_id
                    AND p.empresa_id = o.empresa_id AND p.tipo_referencia = 'VENTA'
                WHERE o.empresa_id = ? AND c.lote_id = ? AND o.activo
                  AND (t.codigo = 'AJUSTE_VENTA' OR (t.codigo = 'PICKING' AND p.id IS NOT NULL))%s
                ORDER BY o.fecha_operacion, o.id
                """.formatted(en("o.bodega_id", bodegas)), (rs, i) -> new Venta(rs.getLong("venta_id"), entero(rs, "linea_id"), rs.getString("salida"),
                entero(rs, "salida_id"), rs.getLong("operacion_id"), rs.getLong("contenedor_id"),
                rs.getString("codigo_barras"), rs.getBigDecimal("cantidad"),
                rs.getObject("fecha_operacion", OffsetDateTime.class)), empresaId, loteId);
    }

    public EntradasSalidas entradasSalidas(Long empresaId, Long loteId, Set<Long> bodegas) {
        return jdbc.queryForObject("""
                SELECT COALESCE(SUM(o.cantidad) FILTER (WHERE o.cantidad > 0), 0),
                       COALESCE(-SUM(o.cantidad) FILTER (WHERE o.cantidad < 0), 0)
                FROM inv_operaciones o
                JOIN inv_contenedores c ON c.id = o.contenedor_id
                JOIN inv_tipos_operacion t ON t.id = o.tipo_operacion_id
                WHERE o.empresa_id = ? AND c.lote_id = ? AND o.activo
                  AND t.codigo NOT IN ('SALIDA_MOVIMIENTO', 'ENTRADA_MOVIMIENTO',
                                       'SALIDA_CAMBIO_UNIDAD', 'ENTRADA_CAMBIO_UNIDAD')%s
                """.formatted(en("o.bodega_id", bodegas)), (rs, i) -> new EntradasSalidas(rs.getBigDecimal(1), rs.getBigDecimal(2)), empresaId, loteId);
    }

    private static String en(String columna, Set<Long> bodegas) {
        return bodegas.isEmpty() ? "" : " AND " + columna + " IN ("
                + bodegas.stream().map(String::valueOf).collect(Collectors.joining(",")) + ")";
    }

    private static Long entero(ResultSet rs, String columna) throws SQLException {
        long valor = rs.getLong(columna);
        return rs.wasNull() ? null : valor;
    }
}
