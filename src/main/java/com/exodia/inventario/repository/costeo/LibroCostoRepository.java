package com.exodia.inventario.repository.costeo;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.sql.Types;
import java.time.OffsetDateTime;
import java.util.List;

/** Lectura del libro de costos de un producto, en el orden del kardex. */
@Repository
@RequiredArgsConstructor
public class LibroCostoRepository {

    public record Asiento(long operacionId, OffsetDateTime fecha, long bodegaId, long unidadId, BigDecimal cantidad,
                          BigDecimal importe, BigDecimal saldoCantidad, BigDecimal saldoImporte,
                          BigDecimal costoUnitario, boolean interno) {

        /** Promedio de la empresa tras este asiento; los internos no lo mueven. */
        public BigDecimal promedio() {
            return saldoCantidad.signum() > 0
                    ? saldoImporte.divide(saldoCantidad, MathContext.DECIMAL128).setScale(10, RoundingMode.HALF_UP)
                    : costoUnitario;
        }
    }

    private final NamedParameterJdbcTemplate jdbc;

    public List<Asiento> de(long empresaId, long productoId) {
        return jdbc.query("""
                SELECT c.operacion_id, o.fecha_operacion, c.bodega_id, c.unidad_id, c.cantidad, c.importe,
                       c.saldo_cantidad, c.saldo_importe, c.costo_unitario, c.interno
                FROM inv_costos_operacion c JOIN inv_operaciones o ON o.id = c.operacion_id
                WHERE c.empresa_id = :e AND c.producto_id = :p AND o.activo
                ORDER BY o.fecha_operacion, o.id
                """, new MapSqlParameterSource("e", empresaId).addValue("p", productoId),
                (rs, i) -> new Asiento(rs.getLong(1), rs.getObject(2, OffsetDateTime.class), rs.getLong(3),
                        rs.getLong(4), rs.getBigDecimal(5), rs.getBigDecimal(6), rs.getBigDecimal(7),
                        rs.getBigDecimal(8), rs.getBigDecimal(9), rs.getBoolean(10)));
    }

    /** Productos con movimiento en el período o saldo al empezarlo. */
    public List<Long> productos(long empresaId, Long bodegaId, OffsetDateTime desde, OffsetDateTime hasta,
                                int limite, long salto) {
        return jdbc.queryForList(PRODUCTOS + " ORDER BY producto_id LIMIT :limite OFFSET :salto",
                periodo(empresaId, bodegaId, desde, hasta).addValue("limite", limite).addValue("salto", salto),
                Long.class);
    }

    public long contarProductos(long empresaId, Long bodegaId, OffsetDateTime desde, OffsetDateTime hasta) {
        return jdbc.queryForObject("SELECT count(*) FROM (" + PRODUCTOS + ") t",
                periodo(empresaId, bodegaId, desde, hasta), Long.class);
    }

    // El saldo se suma en unidad base; lo que no tenga costo fijado, aparte, para no anularlo con otra unidad.
    private static final String PRODUCTOS = """
            SELECT o.producto_id FROM inv_operaciones o
            LEFT JOIN inv_costos_operacion c ON c.operacion_id = o.id
            WHERE o.empresa_id = :e AND o.activo AND (CAST(:b AS BIGINT) IS NULL OR o.bodega_id = :b)
              AND (CAST(:h AS TIMESTAMPTZ) IS NULL OR o.fecha_operacion <= :h)
            GROUP BY o.producto_id
            HAVING bool_or(CAST(:d AS TIMESTAMPTZ) IS NULL OR o.fecha_operacion >= :d)
                OR round(COALESCE(SUM(c.cantidad), 0), 6) <> 0
                OR COALESCE(SUM(o.cantidad) FILTER (WHERE c.operacion_id IS NULL), 0) <> 0
            """;

    private static MapSqlParameterSource periodo(long empresaId, Long bodegaId, OffsetDateTime desde,
                                                 OffsetDateTime hasta) {
        return new MapSqlParameterSource("e", empresaId).addValue("b", bodegaId, Types.BIGINT)
                .addValue("d", desde, Types.TIMESTAMP_WITH_TIMEZONE)
                .addValue("h", hasta, Types.TIMESTAMP_WITH_TIMEZONE);
    }
}
