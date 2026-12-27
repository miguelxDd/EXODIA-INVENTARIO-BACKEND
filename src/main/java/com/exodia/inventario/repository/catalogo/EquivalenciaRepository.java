package com.exodia.inventario.repository.catalogo;

import com.exodia.inventario.domain.enums.Magnitud;
import com.exodia.inventario.domain.enums.TipoOperacionConversion;
import com.exodia.inventario.domain.servicio.MedidasUnidad;
import com.exodia.inventario.domain.servicio.ReglasConversion;
import com.exodia.inventario.domain.vo.MedidaUnidad;
import com.exodia.inventario.domain.vo.ReglaConversion;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Types;
import java.util.Map;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class EquivalenciaRepository implements MedidasUnidad, ReglasConversion {

    private final NamedParameterJdbcTemplate jdbc;

    @Override
    public Optional<MedidaUnidad> medida(long empresaId, long unidadId) {
        return jdbc.query("SELECT magnitud, factor_referencia FROM inv_unidades WHERE empresa_id = :e AND id = :u",
                        Map.of("e", empresaId, "u", unidadId),
                        (rs, i) -> new MedidaUnidad(Magnitud.valueOf(rs.getString(1)), rs.getBigDecimal(2)))
                .stream().findFirst();
    }

    @Override
    public Optional<ReglaConversion> buscar(long empresaId, Long productoId, long unidadOrigenId,
                                            long unidadDestinoId) {
        var parametros = new MapSqlParameterSource("e", empresaId)
                .addValue("p", productoId, Types.BIGINT)
                .addValue("o", unidadOrigenId)
                .addValue("d", unidadDestinoId);
        return jdbc.query("""
                SELECT id, producto_id, unidad_origen_id, factor_conversion, tipo_operacion
                FROM inv_conversiones
                WHERE empresa_id = :e AND activo AND factor_conversion > 0
                  AND (producto_id IS NULL OR producto_id = :p)
                  AND ((unidad_origen_id = :o AND unidad_destino_id = :d)
                    OR (unidad_origen_id = :d AND unidad_destino_id = :o))
                ORDER BY producto_id NULLS LAST, (unidad_origen_id = :o) DESC, id
                LIMIT 1
                """, parametros, (rs, i) -> new ReglaConversion(rs.getLong("id"),
                rs.getObject("producto_id", Long.class), rs.getLong("unidad_origen_id"),
                rs.getBigDecimal("factor_conversion"),
                TipoOperacionConversion.valueOf(rs.getString("tipo_operacion"))))
                .stream().findFirst();
    }
}
