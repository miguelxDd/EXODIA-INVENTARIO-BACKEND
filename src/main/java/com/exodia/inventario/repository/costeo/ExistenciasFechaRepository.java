package com.exodia.inventario.repository.costeo;

import java.util.Set;
import com.exodia.inventario.repository.projection.ExistenciaCorte;
import com.exodia.inventario.repository.projection.MovimientoRegistro;
import com.exodia.inventario.repository.projection.TramoConsulta;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Types;
import java.time.LocalDate;
import java.util.List;

/** Existencias y registro de control a una fecha, leídos del costo fijado en cada movimiento. */
@Repository
@RequiredArgsConstructor
public class ExistenciasFechaRepository {

    private static final String CORTE = """
            WITH saldo AS (
                SELECT DISTINCT ON (producto_id) producto_id, unidad_id, saldo_cantidad,
                       CASE WHEN saldo_cantidad > 0 THEN saldo_importe / saldo_cantidad ELSE costo_unitario END AS costo
                FROM inv_costos_operacion
                WHERE empresa_id = :e AND NOT interno AND fecha <= :f
                  AND (CAST(:p AS BIGINT) IS NULL OR producto_id = :p)
                ORDER BY producto_id, fecha DESC, operacion_id DESC
            ), fisico AS (
                SELECT producto_id, SUM(cantidad) AS total,
                       COALESCE(SUM(cantidad) FILTER (WHERE bodega_id IN (:bs)), 0) AS en_bodega
                FROM inv_costos_operacion
                WHERE empresa_id = :e AND fecha <= :f AND (CAST(:p AS BIGINT) IS NULL OR producto_id = :p)
                GROUP BY producto_id
            ), filas AS (
                SELECT s.producto_id, s.unidad_id,
                       CASE WHEN NOT :filtra THEN s.saldo_cantidad ELSE x.en_bodega END AS cantidad,
                       round(s.costo, 10) AS costo,
                       CASE WHEN NOT :filtra THEN round(s.saldo_cantidad - x.total, 6) ELSE 0 END AS transito
                FROM saldo s JOIN fisico x ON x.producto_id = s.producto_id
            )
            """;

    private static final String POR_BODEGA = """
            SELECT c.producto_id, c.bodega_id, s.unidad_id, trim_scale(SUM(c.cantidad)) AS cantidad,
                   trim_scale(round(s.costo, 10)) AS costo, 0 AS transito
            FROM inv_costos_operacion c JOIN saldo s ON s.producto_id = c.producto_id
            WHERE c.empresa_id = :e AND c.fecha <= :f
              AND (NOT :filtra OR c.bodega_id IN (:bs))
            GROUP BY c.producto_id, c.bodega_id, s.unidad_id, s.costo
            HAVING SUM(c.cantidad) > 0.000001
            """;

    private static final String REGISTRO = """
            WITH mov AS (
                SELECT v.operacion_id, v.producto_id, v.bodega_id, v.fecha, v.correlativo, v.tipo_operacion,
                       v.tipo_documento, v.numero_documento, v.fecha_documento, v.tercero_id, v.tercero_nombre,
                       v.tercero_pais, v.origen_costo, v.cantidad, v.costo_unitario, v.importe, v.unidad_id,
                       CASE WHEN NOT :filtra THEN v.saldo_cantidad
                            ELSE SUM(v.cantidad) OVER w END AS saldo_unidades,
                       CASE WHEN NOT :filtra THEN v.saldo_importe
                            ELSE SUM(v.cantidad) OVER w * CASE WHEN v.saldo_cantidad > 0
                                 THEN v.saldo_importe / v.saldo_cantidad ELSE v.costo_unitario END END AS saldo_monto
                FROM inv_v_registro v
                WHERE v.empresa_id = :e AND v.fecha <= :h
                  AND (CAST(:p AS BIGINT) IS NULL OR v.producto_id = :p)
                  AND CASE WHEN NOT :filtra THEN NOT v.interno
                           ELSE v.bodega_id IN (:bs) AND (NOT v.interno
                                OR v.tipo_operacion IN ('SALIDA_TRANSFERENCIA', 'ENTRADA_TRANSFERENCIA')) END
                WINDOW w AS (PARTITION BY v.producto_id ORDER BY v.fecha, v.operacion_id)
            ), previo AS (
                SELECT DISTINCT ON (producto_id) producto_id, saldo_unidades, saldo_monto, unidad_id
                FROM mov WHERE fecha < :d
                ORDER BY producto_id, fecha DESC, operacion_id DESC
            ), productos AS (
                SELECT producto_id FROM mov WHERE fecha >= :d
                UNION
                SELECT producto_id FROM previo WHERE round(saldo_unidades, 6) <> 0
            ), filas AS (
                SELECT 0 AS orden, 0 AS correlativo, CAST(:d AS DATE) - 1 AS fecha, CAST(NULL AS BIGINT) AS operacion_id,
                       'SALDO_ANTERIOR' AS tipo_operacion, x.producto_id, CAST(:b AS BIGINT) AS bodega_id,
                       CAST(NULL AS VARCHAR) AS tipo_documento, CAST(NULL AS VARCHAR) AS numero_documento,
                       CAST(NULL AS DATE) AS fecha_documento, CAST(NULL AS BIGINT) AS tercero_id,
                       CAST(NULL AS VARCHAR) AS tercero_nombre, CAST(NULL AS VARCHAR) AS tercero_pais,
                       CAST(NULL AS VARCHAR) AS origen_costo, CAST(0 AS NUMERIC) AS cantidad,
                       CASE WHEN a.saldo_unidades > 0 THEN round(a.saldo_monto / a.saldo_unidades, 10) ELSE 0 END
                           AS costo_unitario,
                       CAST(0 AS NUMERIC) AS importe, COALESCE(a.saldo_unidades, 0) AS saldo_unidades,
                       COALESCE(a.saldo_monto, 0) AS saldo_monto,
                       CASE WHEN round(a.saldo_unidades, 6) <> 0 THEN a.unidad_id
                            ELSE (SELECT m.unidad_id FROM mov m WHERE m.producto_id = x.producto_id AND m.fecha >= :d
                                  ORDER BY m.fecha, m.operacion_id LIMIT 1) END AS unidad_id
                FROM productos x LEFT JOIN previo a ON a.producto_id = x.producto_id
                UNION ALL
                SELECT 1, COALESCE(correlativo, 0), fecha, operacion_id, tipo_operacion, producto_id, bodega_id,
                       tipo_documento, numero_documento, fecha_documento, tercero_id, tercero_nombre, tercero_pais,
                       origen_costo, cantidad, costo_unitario, importe, saldo_unidades, saldo_monto, unidad_id
                FROM mov WHERE fecha >= :d
            )
            """;

    private static final RowMapper<ExistenciaCorte> EXISTENCIA = (rs, i) -> new ExistenciaCorte(
            rs.getLong("producto_id"), rs.getObject("bodega_id", Long.class), rs.getLong("unidad_id"),
            rs.getBigDecimal("cantidad"), rs.getBigDecimal("costo"), rs.getBigDecimal("transito"));

    private final NamedParameterJdbcTemplate jdbc;

    public List<ExistenciaCorte> corte(long empresaId, LocalDate fecha, Set<Long> bodegas, Long productoId,
                                       TramoConsulta tramo) {
        return jdbc.query(CORTE + """
                SELECT producto_id, CAST(:b AS BIGINT) AS bodega_id, unidad_id, trim_scale(cantidad) AS cantidad,
                       trim_scale(costo) AS costo, trim_scale(transito) AS transito
                FROM filas WHERE cantidad > 0.000001 ORDER BY producto_id LIMIT :limite OFFSET :salto
                """, parametros(empresaId, fecha, bodegas, productoId)
                .addValue("limite", tramo.limite()).addValue("salto", tramo.salto()), EXISTENCIA);
    }

    public long contarCorte(long empresaId, LocalDate fecha, Set<Long> bodegas, Long productoId) {
        return jdbc.queryForObject(CORTE + "SELECT count(*) FROM filas WHERE cantidad > 0.000001",
                parametros(empresaId, fecha, bodegas, productoId), Long.class);
    }

    /** Una fila por producto y bodega, sin lo que está en tránsito. */
    public List<ExistenciaCorte> porBodega(long empresaId, LocalDate fecha, Set<Long> bodegas, Long productoId) {
        return jdbc.query(CORTE + POR_BODEGA + " ORDER BY c.bodega_id, c.producto_id",
                parametros(empresaId, fecha, bodegas, productoId), EXISTENCIA);
    }

    public List<ExistenciaCorte> porBodega(long empresaId, LocalDate fecha, Set<Long> bodegas, Long productoId,
                                           TramoConsulta tramo) {
        return jdbc.query(CORTE + POR_BODEGA + " ORDER BY c.bodega_id, c.producto_id LIMIT :limite OFFSET :salto",
                parametros(empresaId, fecha, bodegas, productoId)
                        .addValue("limite", tramo.limite()).addValue("salto", tramo.salto()), EXISTENCIA);
    }

    public long contarPorBodega(long empresaId, LocalDate fecha, Set<Long> bodegas, Long productoId) {
        return jdbc.queryForObject(CORTE + "SELECT count(*) FROM (" + POR_BODEGA + ") t",
                parametros(empresaId, fecha, bodegas, productoId), Long.class);
    }

    public List<MovimientoRegistro> registro(long empresaId, LocalDate desde, LocalDate hasta, Long productoId,
                                             Set<Long> bodegas, TramoConsulta tramo) {
        return jdbc.query(REGISTRO + """
                SELECT correlativo, fecha, operacion_id, tipo_operacion, producto_id, bodega_id, tipo_documento,
                       numero_documento, fecha_documento, tercero_id, tercero_nombre, tercero_pais, origen_costo,
                       trim_scale(GREATEST(cantidad, 0)) AS entrada, trim_scale(GREATEST(-cantidad, 0)) AS salida,
                       trim_scale(round(saldo_unidades, 10)) AS saldo_unidades,
                       trim_scale(round(costo_unitario, 10)) AS costo_unitario,
                       trim_scale(round(GREATEST(importe, 0), 10)) AS entrada_monto,
                       trim_scale(round(GREATEST(-importe, 0), 10)) AS salida_monto,
                       trim_scale(round(saldo_monto, 10)) AS saldo_monto, unidad_id
                FROM filas ORDER BY producto_id, orden, fecha, operacion_id LIMIT :limite OFFSET :salto
                """, rango(empresaId, desde, hasta, productoId, bodegas)
                .addValue("limite", tramo.limite()).addValue("salto", tramo.salto()),
                (rs, i) -> new MovimientoRegistro(
                        rs.getLong("correlativo"), rs.getObject("fecha", LocalDate.class),
                        rs.getObject("operacion_id", Long.class), rs.getString("tipo_operacion"),
                        rs.getLong("producto_id"), rs.getObject("bodega_id", Long.class),
                        rs.getString("tipo_documento"), rs.getString("numero_documento"),
                        rs.getObject("fecha_documento", LocalDate.class), rs.getObject("tercero_id", Long.class),
                        rs.getString("tercero_nombre"), rs.getString("tercero_pais"), rs.getString("origen_costo"),
                        rs.getBigDecimal("entrada"), rs.getBigDecimal("salida"), rs.getBigDecimal("saldo_unidades"),
                        rs.getBigDecimal("costo_unitario"), rs.getBigDecimal("entrada_monto"),
                        rs.getBigDecimal("salida_monto"), rs.getBigDecimal("saldo_monto"),
                        rs.getObject("unidad_id", Long.class)));
    }

    public long contarRegistro(long empresaId, LocalDate desde, LocalDate hasta, Long productoId, Set<Long> bodegas) {
        return jdbc.queryForObject(REGISTRO + "SELECT count(*) FROM filas",
                rango(empresaId, desde, hasta, productoId, bodegas), Long.class);
    }

    private MapSqlParameterSource parametros(long empresaId, LocalDate fecha, Set<Long> bodegas, Long productoId) {
        return new MapSqlParameterSource("e", empresaId).addValue("f", fecha)
                .addValue("b", unica(bodegas), Types.BIGINT).addValue("filtra", !bodegas.isEmpty())
                .addValue("bs", bodegas.isEmpty() ? Set.of(-1L) : bodegas).addValue("p", productoId, Types.BIGINT);
    }

    private MapSqlParameterSource rango(long empresaId, LocalDate desde, LocalDate hasta, Long productoId,
                                        Set<Long> bodegas) {
        return new MapSqlParameterSource("e", empresaId).addValue("d", desde).addValue("h", hasta)
                .addValue("b", unica(bodegas), Types.BIGINT).addValue("filtra", !bodegas.isEmpty())
                .addValue("bs", bodegas.isEmpty() ? Set.of(-1L) : bodegas).addValue("p", productoId, Types.BIGINT);
    }

    private static Long unica(Set<Long> bodegas) {
        return bodegas.size() == 1 ? bodegas.iterator().next() : null;
    }
}
