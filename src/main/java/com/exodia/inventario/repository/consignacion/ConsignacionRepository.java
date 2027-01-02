package com.exodia.inventario.repository.consignacion;

import com.exodia.inventario.repository.projection.ConsumoConsignado;
import com.exodia.inventario.repository.projection.DevueltoConsignado;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Types;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.Map;

@Repository
@RequiredArgsConstructor
public class ConsignacionRepository {

    // Una salida entre ubicaciones, conversiones o la devolución al dueño no son consumo.
    private static final String CONSUMOS = """
            SELECT * FROM (
                SELECT o.id, o.contenedor_id, o.producto_id, o.consignante_id,
                       -o.cantidad - COALESCE((SELECT SUM(r.cantidad) FROM inv_consignacion_reversiones r
                               JOIN inv_operaciones v ON v.id = r.operacion_id AND v.activo
                               WHERE r.consumo_id = o.id), 0) AS cantidad,
                       o.fecha_operacion, o.bodega_id, o.unidad_id, o.tipo_referencia, o.referencia_id,
                       EXISTS (SELECT 1 FROM inv_consumos_liquidados l WHERE l.operacion_id = o.id) AS liquidado
                FROM inv_operaciones o JOIN inv_tipos_operacion t ON t.id = o.tipo_operacion_id
                WHERE o.empresa_id = :e AND o.activo AND o.consignante_id IS NOT NULL AND o.cantidad < 0
                  AND t.codigo IN ('PICKING', 'AJUSTE_NEGATIVO', 'AJUSTE_VENTA', 'MERMA', 'CONTEO_NEGATIVO')
            ) c
            """;

    private static final String DE_LA_VENTA = CONSUMOS + """
            WHERE NOT liquidado AND cantidad > 0 AND producto_id = :p AND unidad_id = :u
              AND ((tipo_referencia = 'VENTA' AND referencia_id = :v)
                OR (tipo_referencia = 'PICKING' AND referencia_id IN (SELECT id FROM inv_ordenes_picking
                        WHERE empresa_id = :e AND tipo_referencia = 'VENTA' AND referencia_id = :v)))
            ORDER BY id
            """;

    private static final RowMapper<ConsumoConsignado> CONSUMO = (rs, i) -> new ConsumoConsignado(rs.getLong(1),
            rs.getLong(2), rs.getLong(3), rs.getLong(4), rs.getBigDecimal(5),
            enElSalvador(rs.getObject(6, OffsetDateTime.class)));

    private final NamedParameterJdbcTemplate jdbc;

    public List<ConsumoConsignado> pendientes(long empresaId, long bodegaId, LocalDate desde, LocalDate hasta,
                                              Long proveedorId) {
        return jdbc.query(CONSUMOS + """
                WHERE NOT liquidado AND cantidad > 0 AND bodega_id = :b
                  AND (fecha_operacion AT TIME ZONE 'America/El_Salvador')::date BETWEEN :d AND :h
                  AND (CAST(:p AS BIGINT) IS NULL OR consignante_id = :p)
                ORDER BY id
                """, new MapSqlParameterSource("e", empresaId).addValue("b", bodegaId).addValue("d", desde)
                .addValue("h", hasta).addValue("p", proveedorId, Types.BIGINT), CONSUMO);
    }

    public List<ConsumoConsignado> consumos(long empresaId, Collection<Long> movimientoIds) {
        return jdbc.query(CONSUMOS + " WHERE id IN (:ids) ORDER BY id",
                Map.of("e", empresaId, "ids", movimientoIds), CONSUMO);
    }

    /** Consumos de una venta que aún se pueden revertir, del más antiguo al más nuevo. */
    public List<ConsumoConsignado> deVenta(long empresaId, long ventaId, long productoId, long unidadId) {
        return jdbc.query(DE_LA_VENTA,
                Map.of("e", empresaId, "v", ventaId, "p", productoId, "u", unidadId), CONSUMO);
    }

    public void revertir(long empresaId, long consumoId, long operacionId, BigDecimal cantidad) {
        jdbc.update("""
                INSERT INTO inv_consignacion_reversiones (empresa_id, consumo_id, operacion_id, cantidad)
                VALUES (:e, :c, :o, :q)
                """, Map.of("e", empresaId, "c", consumoId, "o", operacionId, "q", cantidad));
    }

    public long crearDevolucion(long empresaId, long proveedorId, long bodegaId, String comentarios) {
        return jdbc.queryForObject("""
                INSERT INTO inv_devoluciones_consignacion (empresa_id, proveedor_id, bodega_id, comentarios)
                VALUES (:e, :p, :b, :c) RETURNING id
                """, new MapSqlParameterSource("e", empresaId).addValue("p", proveedorId).addValue("b", bodegaId)
                .addValue("c", comentarios, Types.VARCHAR), Long.class);
    }

    public List<DevueltoConsignado> devueltos(long empresaId, long bodegaId, LocalDate desde, LocalDate hasta,
                                              Long proveedorId) {
        return jdbc.query("""
                SELECT o.id, o.producto_id, o.consignante_id, -o.cantidad, o.fecha_operacion,
                       'DC-' || lpad(d.id::text, 6, '0')
                FROM inv_operaciones o
                JOIN inv_devoluciones_consignacion d ON o.tipo_referencia = 'DEVOLUCION_CONSIGNACION'
                     AND d.id = o.referencia_id
                WHERE o.empresa_id = :e AND o.activo AND o.bodega_id = :b
                  AND (o.fecha_operacion AT TIME ZONE 'America/El_Salvador')::date BETWEEN :d AND :h
                  AND (CAST(:p AS BIGINT) IS NULL OR o.consignante_id = :p)
                ORDER BY o.id
                """, new MapSqlParameterSource("e", empresaId).addValue("b", bodegaId).addValue("d", desde)
                .addValue("h", hasta).addValue("p", proveedorId, Types.BIGINT),
                (rs, i) -> new DevueltoConsignado(rs.getLong(1), rs.getLong(2), rs.getLong(3), rs.getBigDecimal(4),
                        enElSalvador(rs.getObject(5, OffsetDateTime.class)), rs.getString(6)));
    }

    // Compras toma el día de los primeros diez caracteres.
    private static OffsetDateTime enElSalvador(OffsetDateTime fecha) {
        return fecha.withOffsetSameInstant(ZoneOffset.ofHours(-6));
    }

    public long crearLiquidacion(long empresaId, long proveedorId, String numero) {
        return jdbc.queryForObject("""
                INSERT INTO inv_liquidaciones_consignacion (empresa_id, proveedor_id, numero)
                VALUES (:e, :p, :n) RETURNING id
                """, new MapSqlParameterSource("e", empresaId).addValue("p", proveedorId)
                .addValue("n", numero, Types.VARCHAR), Long.class);
    }

    /** {@code false} si ya estaba liquidado; con otra liquidación en curso, espera a que termine. */
    public boolean marcarLiquidado(long empresaId, long liquidacionId, long movimientoId, BigDecimal cantidad,
                                   BigDecimal precioUnitario, BigDecimal importe) {
        return jdbc.update("""
                INSERT INTO inv_consumos_liquidados (operacion_id, liquidacion_id, empresa_id, cantidad,
                    precio_unitario, importe)
                VALUES (:o, :l, :e, :c, :p, :i) ON CONFLICT DO NOTHING
                """, Map.of("o", movimientoId, "l", liquidacionId, "e", empresaId, "c", cantidad,
                "p", precioUnitario, "i", importe)) == 1;
    }

    public boolean pendiente(long empresaId, long productoId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM inv_operaciones WHERE empresa_id = :e AND producto_id = :p AND activo
                               AND consignante_id IS NOT NULL
                               GROUP BY contenedor_id HAVING SUM(cantidad) <> 0)
                    OR EXISTS (""" + CONSUMOS + """
                               WHERE NOT liquidado AND cantidad > 0 AND producto_id = :p)
                """, Map.of("e", empresaId, "p", productoId), Boolean.class));
    }

    public boolean bodegaConSaldo(long empresaId, long bodegaId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM inv_operaciones WHERE empresa_id = :e AND bodega_id = :b AND activo
                               GROUP BY contenedor_id HAVING SUM(cantidad) <> 0)
                """, Map.of("e", empresaId, "b", bodegaId), Boolean.class));
    }
}
