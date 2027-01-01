package com.exodia.inventario.repository.contenedor;

import com.exodia.inventario.repository.projection.ContenedorConsolidado;
import com.exodia.inventario.repository.projection.FiltroStock;
import com.exodia.inventario.repository.projection.TotalStock;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class ConsultaStockRepository {

    private static final String FILAS = """
            SELECT c.id AS contenedor_id, c.codigo_barras, c.producto_id, c.proveedor_id, c.unidad_id, c.bodega_id,
                   c.ubicacion_id, c.precio_unitario, c.numero_lote, c.fecha_vencimiento, ec.codigo AS estado_codigo,
                   s.saldo AS stock_cantidad,
                   COALESCE((SELECT SUM(r.cantidad_reservada - r.cantidad_cumplida) FROM inv_reservas r
                             WHERE r.contenedor_id = c.id AND r.estado IN ('PENDIENTE','PARCIAL')), 0) AS cantidad_reservada,
                   c.sscc, c.consignante_id
            FROM inv_contenedores c
            JOIN inv_estados_contenedor ec ON ec.id = c.estado_id
            CROSS JOIN LATERAL (SELECT COALESCE(SUM(o.cantidad), 0) AS saldo FROM inv_operaciones o
                                WHERE o.contenedor_id = c.id AND o.activo) s
            WHERE c.empresa_id = :empresaId AND c.activo AND s.saldo > 0
            """;

    private final NamedParameterJdbcTemplate jdbc;

    public List<ContenedorConsolidado> buscar(Long empresaId, FiltroStock filtro, int limite, long desde) {
        var parametros = parametros(empresaId, filtro).addValue("limite", limite).addValue("desde", desde);
        return jdbc.query(FILAS + condiciones(filtro) + " ORDER BY c.id LIMIT :limite OFFSET :desde", parametros,
                new DataClassRowMapper<>(ContenedorConsolidado.class));
    }

    public TotalStock totalizar(Long empresaId, FiltroStock filtro) {
        return jdbc.queryForObject("SELECT COUNT(*) AS contenedores, "
                        + "COALESCE(SUM(f.stock_cantidad * f.precio_unitario), 0) AS valor_total FROM ("
                        + FILAS + condiciones(filtro) + ") f",
                parametros(empresaId, filtro), new DataClassRowMapper<>(TotalStock.class));
    }

    private static String condiciones(FiltroStock filtro) {
        var sql = new StringBuilder();
        if (hay(filtro.bodegaIds())) sql.append(" AND c.bodega_id IN (:bodegaIds)");
        if (hay(filtro.productoIds())) sql.append(" AND c.producto_id IN (:productoIds)");
        if (filtro.proveedorId() != null) sql.append(" AND c.proveedor_id = :proveedorId");
        if (filtro.ubicacionId() != null) sql.append(" AND c.ubicacion_id = :ubicacionId");
        if (filtro.codigoBarras() != null) sql.append(" AND c.codigo_barras = :codigoBarras");
        if (filtro.numeroLote() != null) sql.append(" AND c.numero_lote = :numeroLote");
        return sql.toString();
    }

    private static MapSqlParameterSource parametros(Long empresaId, FiltroStock filtro) {
        return new MapSqlParameterSource("empresaId", empresaId)
                .addValue("bodegaIds", filtro.bodegaIds())
                .addValue("productoIds", filtro.productoIds())
                .addValue("proveedorId", filtro.proveedorId())
                .addValue("ubicacionId", filtro.ubicacionId())
                .addValue("codigoBarras", filtro.codigoBarras())
                .addValue("numeroLote", filtro.numeroLote());
    }

    private static boolean hay(Collection<Long> ids) {
        return ids != null && !ids.isEmpty();
    }
}
