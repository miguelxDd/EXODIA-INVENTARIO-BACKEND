package com.exodia.inventario.repository.costeo;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Types;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class AjusteCostoRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public record Aplicado(long productoId, BigDecimal capitalizado, BigDecimal variacion) {}

    public long insertar(long empresaId, String clave, long ordenId, long productoId, BigDecimal diferencia,
                         BigDecimal capitalizado, BigDecimal variacion) {
        return jdbc.queryForObject("""
                INSERT INTO inv_ajustes_costo (empresa_id, clave, orden_id, producto_id, diferencia, capitalizado,
                    variacion)
                VALUES (:e, :k, :o, :p, :d, :c, :v) RETURNING id
                """, new MapSqlParameterSource("e", empresaId).addValue("k", clave).addValue("o", ordenId)
                .addValue("p", productoId).addValue("d", diferencia).addValue("c", capitalizado)
                .addValue("v", variacion), Long.class);
    }

    public void enlazar(long id, Long operacionId) {
        jdbc.update("UPDATE inv_ajustes_costo SET operacion_id = :o WHERE id = :id",
                new MapSqlParameterSource("id", id).addValue("o", operacionId, Types.BIGINT));
    }

    public List<Aplicado> de(long empresaId, String clave) {
        return jdbc.query("""
                SELECT producto_id, capitalizado, variacion FROM inv_ajustes_costo
                WHERE empresa_id = :e AND clave = :k ORDER BY producto_id
                """, Map.of("e", empresaId, "k", clave),
                (rs, i) -> new Aplicado(rs.getLong(1), rs.getBigDecimal(2), rs.getBigDecimal(3)));
    }

    /** Cualquier contenedor del producto sirve para colgar la revalorización; mejor uno con existencia. */
    public Optional<Long> contenedor(long empresaId, long productoId) {
        return jdbc.queryForList("""
                SELECT c.id FROM inv_contenedores c
                LEFT JOIN inv_operaciones o ON o.contenedor_id = c.id AND o.activo
                WHERE c.empresa_id = :e AND c.producto_id = :p AND c.consignante_id IS NULL
                GROUP BY c.id
                ORDER BY (COALESCE(SUM(o.cantidad), 0) > 0) DESC, c.id DESC
                LIMIT 1
                """, Map.of("e", empresaId, "p", productoId), Long.class).stream().findFirst();
    }
}
