package com.exodia.inventario.repository.contenedor;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Lo que puede salir hacia un proveedor: cualquier contenedor con stock sin reservar, también el que está en
 * cuarentena o sin ubicar, que es donde suele esperar lo que se devuelve.
 */
@Repository
@RequiredArgsConstructor
public class DevolucionStockRepository {
    private final NamedParameterJdbcTemplate jdbc;

    public record Candidato(long contenedorId, long productoId, String codigoBarras, String numeroLote,
                            LocalDate fechaVencimiento, String ubicacion, long unidadId, String unidad,
                            BigDecimal disponible) {}

    public List<Candidato> candidatos(long empresaId, long bodegaId, Collection<Long> productos) {
        return jdbc.query("""
                SELECT * FROM (
                    SELECT c.id, c.producto_id, c.codigo_barras, c.numero_lote, c.fecha_vencimiento, u.codigo AS ubicacion,
                           c.unidad_id, un.nombre AS unidad,
                           COALESCE((SELECT SUM(o.cantidad) FROM inv_operaciones o
                                     WHERE o.contenedor_id = c.id AND o.activo = true), 0)
                           - COALESCE((SELECT SUM(r.cantidad_reservada - r.cantidad_cumplida) FROM inv_reservas r
                                       WHERE r.contenedor_id = c.id AND r.estado IN ('PENDIENTE','PARCIAL')), 0)
                               AS disponible
                    FROM inv_contenedores c
                    JOIN inv_ubicaciones u ON u.id = c.ubicacion_id
                    JOIN inv_unidades un ON un.id = c.unidad_id
                    WHERE c.empresa_id = :empresa AND c.bodega_id = :bodega AND c.activo = true
                      AND c.producto_id IN (:productos)
                ) x WHERE x.disponible > 0
                ORDER BY x.fecha_vencimiento ASC NULLS LAST, x.id
                """, Map.of("empresa", empresaId, "bodega", bodegaId, "productos", productos),
                (rs, i) -> new Candidato(rs.getLong("id"), rs.getLong("producto_id"), rs.getString("codigo_barras"),
                        rs.getString("numero_lote"),
                        rs.getDate("fecha_vencimiento") == null ? null : rs.getDate("fecha_vencimiento").toLocalDate(),
                        rs.getString("ubicacion"), rs.getLong("unidad_id"), rs.getString("unidad"),
                        rs.getBigDecimal("disponible")));
    }

    /** Lo que salió por una devolución, con el importe al que salió. */
    public record Salida(long contenedorId, BigDecimal cantidad, BigDecimal importe) {}

    public List<Salida> salidas(long empresaId, long devolucionId) {
        return jdbc.query("""
                SELECT o.contenedor_id, -o.cantidad AS cantidad, -k.importe AS importe
                FROM inv_operaciones o
                JOIN inv_tipos_operacion t ON t.id = o.tipo_operacion_id AND t.codigo = 'DEVOLUCION_PROVEEDOR'
                JOIN inv_costos_operacion k ON k.operacion_id = o.id
                WHERE o.empresa_id = :empresa AND o.tipo_referencia = 'DEVOLUCION_PROVEEDOR'
                  AND o.referencia_id = :devolucion AND o.activo = true
                ORDER BY o.id
                """, Map.of("empresa", empresaId, "devolucion", devolucionId),
                (rs, i) -> new Salida(rs.getLong(1), rs.getBigDecimal(2), rs.getBigDecimal(3)));
    }

    public BigDecimal costo(long operacionId) {
        return jdbc.queryForObject("SELECT -importe FROM inv_costos_operacion WHERE operacion_id = :id",
                Map.of("id", operacionId), BigDecimal.class);
    }
}
