package com.exodia.inventario.repository.consignacion;

import com.exodia.inventario.repository.projection.ConsumoConsignado;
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
            SELECT o.id, o.contenedor_id, o.producto_id, o.consignante_id, -o.cantidad, o.fecha_operacion
            FROM inv_operaciones o JOIN inv_tipos_operacion t ON t.id = o.tipo_operacion_id
            WHERE o.empresa_id = :e AND o.activo AND o.consignante_id IS NOT NULL AND o.cantidad < 0
              AND t.codigo IN ('PICKING', 'AJUSTE_NEGATIVO', 'AJUSTE_VENTA', 'MERMA', 'CONTEO_NEGATIVO')
            """;

    private static final RowMapper<ConsumoConsignado> CONSUMO = (rs, i) -> new ConsumoConsignado(rs.getLong(1),
            rs.getLong(2), rs.getLong(3), rs.getLong(4), rs.getBigDecimal(5),
            // Compras toma el día de los primeros diez caracteres: va en la hora de El Salvador.
            rs.getObject(6, OffsetDateTime.class).withOffsetSameInstant(ZoneOffset.ofHours(-6)));

    private final NamedParameterJdbcTemplate jdbc;

    public List<ConsumoConsignado> pendientes(long empresaId, long bodegaId, LocalDate desde, LocalDate hasta,
                                              Long proveedorId) {
        return jdbc.query(CONSUMOS + """
                  AND o.bodega_id = :b
                  AND (o.fecha_operacion AT TIME ZONE 'America/El_Salvador')::date BETWEEN :d AND :h
                  AND NOT EXISTS (SELECT 1 FROM inv_consumos_liquidados l WHERE l.operacion_id = o.id)
                  AND (CAST(:p AS BIGINT) IS NULL OR o.consignante_id = :p)
                ORDER BY o.id
                """, new MapSqlParameterSource("e", empresaId).addValue("b", bodegaId).addValue("d", desde)
                .addValue("h", hasta).addValue("p", proveedorId, Types.BIGINT), CONSUMO);
    }

    public List<ConsumoConsignado> consumos(long empresaId, Collection<Long> movimientoIds) {
        return jdbc.query(CONSUMOS + " AND o.id IN (:ids) ORDER BY o.id",
                Map.of("e", empresaId, "ids", movimientoIds), CONSUMO);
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
                               AND o.producto_id = :p
                               AND NOT EXISTS (SELECT 1 FROM inv_consumos_liquidados l WHERE l.operacion_id = o.id))
                """, Map.of("e", empresaId, "p", productoId), Boolean.class));
    }

    public boolean bodegaConSaldo(long empresaId, long bodegaId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM inv_operaciones WHERE empresa_id = :e AND bodega_id = :b AND activo
                               GROUP BY contenedor_id HAVING SUM(cantidad) <> 0)
                """, Map.of("e", empresaId, "b", bodegaId), Boolean.class));
    }
}
