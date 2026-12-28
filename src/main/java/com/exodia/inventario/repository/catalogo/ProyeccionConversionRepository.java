package com.exodia.inventario.repository.catalogo;

import com.exodia.inventario.domain.enums.TipoOperacionConversion;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Types;
import java.util.Map;
import java.util.Optional;

/** Copia de las equivalencias de Catálogo, con su mismo id. */
@Repository
@RequiredArgsConstructor
public class ProyeccionConversionRepository {

    private static final String MISMO_PAR = """
             empresa_id = :e AND unidad_origen_id = :o AND unidad_destino_id = :d AND id <> :id
             AND producto_id IS NOT DISTINCT FROM :p
            """;

    private final NamedParameterJdbcTemplate jdbc;

    public record Datos(Long productoId, long unidadOrigenId, long unidadDestinoId, BigDecimal factor,
                        TipoOperacionConversion operacion, boolean activo, long version) {}

    public record Guardada(long empresaId, boolean activo, Long version) {}

    public Optional<Guardada> bloquear(long id) {
        return jdbc.query("SELECT empresa_id, activo, version_catalogo FROM inv_conversiones WHERE id = :id FOR UPDATE",
                Map.of("id", id), (rs, i) -> new Guardada(rs.getLong(1), rs.getBoolean(2),
                        rs.getObject(3, Long.class))).stream().findFirst();
    }

    public boolean otraActivaDelPar(long empresaId, long id, Datos datos) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM inv_conversiones WHERE activo AND" + MISMO_PAR,
                parametros(empresaId, id, datos), Long.class) > 0;
    }

    public void guardar(long empresaId, long id, Datos datos) {
        var parametros = parametros(empresaId, id, datos);
        // Otra fila del mismo par es resto de un guardado que Catálogo revirtió o la regla local que reemplaza.
        if (datos.productoId() != null) {
            jdbc.update("DELETE FROM inv_conversiones WHERE" + MISMO_PAR, parametros);
        } else if (datos.activo()) {
            jdbc.update("UPDATE inv_conversiones SET activo = false, modificado_en = now() WHERE activo AND"
                    + MISMO_PAR, parametros);
        }
        jdbc.update("""
                INSERT INTO inv_conversiones (id, empresa_id, producto_id, unidad_origen_id, unidad_destino_id,
                    factor_conversion, tipo_operacion, activo, version_catalogo)
                VALUES (:id, :e, :p, :o, :d, :f, :t, :a, :v)
                ON CONFLICT (id) DO UPDATE SET producto_id = :p, unidad_origen_id = :o, unidad_destino_id = :d,
                    factor_conversion = :f, tipo_operacion = :t, activo = :a, version_catalogo = :v,
                    modificado_en = now()
                """, parametros);
    }

    private static MapSqlParameterSource parametros(long empresaId, long id, Datos datos) {
        return new MapSqlParameterSource("id", id)
                .addValue("e", empresaId)
                .addValue("p", datos.productoId(), Types.BIGINT)
                .addValue("o", datos.unidadOrigenId())
                .addValue("d", datos.unidadDestinoId())
                .addValue("f", datos.factor())
                .addValue("t", datos.operacion().name())
                .addValue("a", datos.activo())
                .addValue("v", datos.version());
    }
}
