package com.exodia.inventario.aplicacion.consulta.conciliacion;

import com.exodia.inventario.interfaz.dto.response.ConciliacionResponse.Diferencia;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.util.List;

/** Recibe {@code :empresaId}; devuelve entidad, entidad_id, esperado, encontrado y detalle. */
public record ReglaCuadreSql(String codigo, int invariante, String descripcion, String sql,
                             NamedParameterJdbcTemplate jdbc) implements ReglaCuadre {

    @Override
    public List<Diferencia> evaluar(Long empresaId, int limite) {
        String acotada = "SELECT * FROM (" + sql + ") d ORDER BY entidad, entidad_id LIMIT :limite";
        return jdbc.query(acotada, new MapSqlParameterSource("empresaId", empresaId).addValue("limite", limite),
                (rs, i) -> new Diferencia(codigo, invariante, rs.getString("entidad"), rs.getLong("entidad_id"),
                        rs.getString("esperado"), rs.getString("encontrado"), rs.getString("detalle")));
    }
}
