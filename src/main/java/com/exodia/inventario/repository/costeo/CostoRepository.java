package com.exodia.inventario.repository.costeo;

import com.exodia.inventario.domain.enums.MetodoCosto;
import com.exodia.inventario.domain.vo.SaldoCosto;
import com.exodia.inventario.repository.projection.CostoOperacion;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class CostoRepository {

    private final NamedParameterJdbcTemplate jdbc;

    /** Bloqueo por empresa y producto hasta el fin de la transacción; existe aunque aún no haya saldo. */
    public void bloquear(long empresaId, long productoId) {
        jdbc.query("SELECT pg_advisory_xact_lock(hashtextextended(:clave, 0))",
                Map.of("clave", "inv-costo:" + empresaId + ":" + productoId), rs -> null);
    }

    public MetodoCosto metodo(long empresaId) {
        return jdbc.queryForList("SELECT metodo_costo FROM inv_configuracion_empresa WHERE empresa_id = :e",
                        Map.of("e", empresaId), String.class)
                .stream().findFirst().map(MetodoCosto::valueOf).orElse(MetodoCosto.PROMEDIO_PONDERADO);
    }

    public record Producto(long unidadBaseId, SaldoCosto saldo) {}

    public Optional<Producto> buscar(long empresaId, long productoId) {
        return jdbc.query("""
                SELECT unidad_id, cantidad, importe, ultimo_costo FROM inv_costos_producto
                WHERE empresa_id = :e AND producto_id = :p
                """, Map.of("e", empresaId, "p", productoId), (rs, i) -> new Producto(rs.getLong(1),
                new SaldoCosto(empresaId, productoId, rs.getBigDecimal(2), rs.getBigDecimal(3), rs.getBigDecimal(4))))
                .stream().findFirst();
    }

    public Optional<Long> unidadBaseConfigurada(long empresaId, long productoId) {
        return jdbc.queryForList("""
                SELECT unidad_base_id FROM inv_configuracion_producto
                WHERE empresa_id = :e AND producto_id = :p AND unidad_base_id IS NOT NULL
                """, Map.of("e", empresaId, "p", productoId), Long.class).stream().findFirst();
    }

    public Optional<Long> unidadBase(long empresaId, long productoId) {
        return buscar(empresaId, productoId).map(Producto::unidadBaseId)
                .or(() -> unidadBaseConfigurada(empresaId, productoId));
    }

    public void guardarSaldo(long unidadBaseId, SaldoCosto saldo) {
        jdbc.update("""
                INSERT INTO inv_costos_producto (empresa_id, producto_id, unidad_id, cantidad, importe, ultimo_costo)
                VALUES (:e, :p, :u, :c, :i, :uc)
                ON CONFLICT (empresa_id, producto_id)
                DO UPDATE SET cantidad = :c, importe = :i, ultimo_costo = :uc
                """, Map.of("e", saldo.empresaId(), "p", saldo.productoId(), "u", unidadBaseId,
                "c", saldo.cantidad(), "i", saldo.importe(), "uc", saldo.ultimoCosto()));
    }

    public record Movimiento(long operacionId, long empresaId, long productoId, long bodegaId, long unidadId,
                             LocalDate fecha, BigDecimal cantidad, BigDecimal costoUnitario, BigDecimal importe,
                             BigDecimal saldoCantidad, BigDecimal saldoImporte, boolean interno, String origenCosto,
                             Long terceroId, String terceroNombre, String terceroPais) {}

    public void insertar(Movimiento m) {
        var p = new MapSqlParameterSource()
                .addValue("o", m.operacionId()).addValue("e", m.empresaId()).addValue("p", m.productoId())
                .addValue("b", m.bodegaId()).addValue("u", m.unidadId()).addValue("f", m.fecha())
                .addValue("c", m.cantidad()).addValue("cu", m.costoUnitario()).addValue("i", m.importe())
                .addValue("sc", m.saldoCantidad()).addValue("si", m.saldoImporte()).addValue("in", m.interno())
                .addValue("oc", m.origenCosto()).addValue("t", m.terceroId()).addValue("tn", m.terceroNombre())
                .addValue("tp", m.terceroPais());
        jdbc.update("""
                INSERT INTO inv_costos_operacion (operacion_id, empresa_id, producto_id, bodega_id, unidad_id, fecha,
                    cantidad, costo_unitario, importe, saldo_cantidad, saldo_importe, interno, origen_costo,
                    tercero_id, tercero_nombre, tercero_pais)
                VALUES (:o, :e, :p, :b, :u, :f, :c, :cu, :i, :sc, :si, :in, :oc, :t, :tn, :tp)
                """, p);
    }

    public Map<Long, CostoOperacion> porOperaciones(long empresaId, Collection<Long> operacionIds) {
        var mapa = new HashMap<Long, CostoOperacion>();
        if (operacionIds.isEmpty()) {
            return mapa;
        }
        jdbc.query("""
                SELECT operacion_id, costo_unitario, importe FROM inv_costos_operacion
                WHERE empresa_id = :e AND operacion_id IN (:ids)
                """, Map.of("e", empresaId, "ids", operacionIds), rs -> {
            mapa.put(rs.getLong(1), new CostoOperacion(rs.getBigDecimal(2), rs.getBigDecimal(3)));
        });
        return mapa;
    }

    public Map<Long, BigDecimal> costosVigentes(long empresaId, Collection<Long> productoIds) {
        var mapa = new HashMap<Long, BigDecimal>();
        if (productoIds.isEmpty()) {
            return mapa;
        }
        jdbc.query("""
                SELECT producto_id, CASE WHEN cantidad > 0 THEN round(importe / cantidad, 10) ELSE ultimo_costo END
                FROM inv_costos_producto WHERE empresa_id = :e AND producto_id IN (:ids)
                """, Map.of("e", empresaId, "ids", productoIds), rs -> {
            mapa.put(rs.getLong(1), rs.getBigDecimal(2));
        });
        return mapa;
    }

    /** Importe neto de lo que movió un documento; {@code signo} 1 solo entradas, -1 solo salidas, 0 todo. */
    public BigDecimal importeDe(long empresaId, String tipoReferencia, long referenciaId, int signo) {
        return jdbc.queryForObject("""
                SELECT COALESCE(SUM(c.importe), 0) FROM inv_costos_operacion c
                JOIN inv_operaciones o ON o.id = c.operacion_id
                WHERE c.empresa_id = :e AND o.tipo_referencia = :t AND o.referencia_id = :r
                  AND (:s = 0 OR sign(o.cantidad) = :s)
                """, Map.of("e", empresaId, "t", tipoReferencia, "r", referenciaId, "s", signo), BigDecimal.class);
    }

    public BigDecimal importeDeMerma(long empresaId, long mermaId) {
        return jdbc.queryForObject("""
                SELECT COALESCE(SUM(c.importe), 0) FROM inv_costos_operacion c
                JOIN inv_registros_merma m ON m.operacion_id = c.operacion_id
                WHERE c.empresa_id = :e AND m.id = :m
                """, Map.of("e", empresaId, "m", mermaId), BigDecimal.class);
    }

    /** Cantidades agrupadas por la unidad base vigente en cada movimiento: distintas unidades no se suman. */
    public record SalidaVenta(Map<Long, BigDecimal> salida, BigDecimal importe, Map<Long, BigDecimal> devuelta) {}

    /** Lo que salió por una venta (picking o ajuste) y lo que ya volvió de ese producto. */
    public SalidaVenta salidaDeVenta(long empresaId, long ventaId, long productoId) {
        var parametros = Map.of("e", empresaId, "v", ventaId, "p", productoId);
        var salida = new HashMap<Long, BigDecimal>();
        var importes = new ArrayList<BigDecimal>();
        jdbc.query("""
                SELECT c.unidad_id, -SUM(c.cantidad), -SUM(c.importe)
                FROM inv_costos_operacion c JOIN inv_operaciones o ON o.id = c.operacion_id
                WHERE c.empresa_id = :e AND c.producto_id = :p AND c.cantidad < 0 AND NOT c.interno
                  AND ((o.tipo_referencia = 'VENTA' AND o.referencia_id = :v)
                    OR (o.tipo_referencia = 'PICKING' AND o.referencia_id IN (
                        SELECT id FROM inv_ordenes_picking
                        WHERE empresa_id = :e AND tipo_referencia = 'VENTA' AND referencia_id = :v)))
                GROUP BY c.unidad_id
                """, parametros, rs -> {
            salida.put(rs.getLong(1), rs.getBigDecimal(2));
            importes.add(rs.getBigDecimal(3));
        });
        var devuelta = new HashMap<Long, BigDecimal>();
        jdbc.query("""
                SELECT c.unidad_id, SUM(c.cantidad)
                FROM inv_costos_operacion c JOIN inv_operaciones o ON o.id = c.operacion_id
                JOIN inv_recepciones r ON o.tipo_referencia = 'RECEPCION' AND r.id = o.referencia_id
                WHERE c.empresa_id = :e AND c.producto_id = :p AND c.cantidad > 0
                  AND r.tipo_recepcion = 'DEVOLUCION' AND r.referencia_origen_id = :v
                GROUP BY c.unidad_id
                """, parametros, rs -> {
            devuelta.put(rs.getLong(1), rs.getBigDecimal(2));
        });
        return new SalidaVenta(salida, importes.stream().reduce(BigDecimal.ZERO, BigDecimal::add), devuelta);
    }
}
