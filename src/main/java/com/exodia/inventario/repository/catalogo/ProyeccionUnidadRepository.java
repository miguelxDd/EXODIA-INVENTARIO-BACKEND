package com.exodia.inventario.repository.catalogo;

import com.exodia.inventario.domain.vo.DatosUnidad;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Types;
import java.util.Map;

@Repository
@RequiredArgsConstructor
public class ProyeccionUnidadRepository {

    private final NamedParameterJdbcTemplate jdbc;

    /** Inserta con el id de Catálogo; una versión que no es mayor que la guardada o un id de otra empresa no cambian nada. */
    public void guardar(long empresaId, long unidadId, DatosUnidad datos) {
        var parametros = new MapSqlParameterSource("id", unidadId)
                .addValue("e", empresaId)
                .addValue("c", datos.codigo())
                .addValue("n", datos.nombre())
                .addValue("a", datos.abreviatura(), Types.VARCHAR)
                .addValue("m", datos.medida().magnitud().name())
                .addValue("f", datos.medida().factorReferencia(), Types.NUMERIC)
                .addValue("d", datos.decimales())
                .addValue("act", datos.activo())
                .addValue("v", datos.version())
                .addValue("mh", datos.codigoMh(), Types.INTEGER);
        jdbc.update("""
                INSERT INTO inv_unidades AS u (id, empresa_id, codigo, nombre, abreviatura, magnitud,
                    factor_referencia, decimales, activo, version_catalogo, codigo_mh)
                VALUES (:id, :e, :c, :n, :a, :m, :f, :d, :act, :v, :mh)
                ON CONFLICT (id) DO UPDATE SET codigo = :c, nombre = :n, abreviatura = :a, magnitud = :m,
                    factor_referencia = :f, decimales = :d, activo = :act, version_catalogo = :v,
                    codigo_mh = COALESCE(:mh, u.codigo_mh),
                    modificado_en = now()
                WHERE u.empresa_id = :e AND (u.version_catalogo IS NULL OR u.version_catalogo < :v)
                """, parametros);
        // El id llega explícito: la secuencia no puede volver a entregarlo.
        jdbc.query("""
                SELECT setval('inv_unidades_id_seq', :id) FROM inv_unidades_id_seq WHERE last_value <= :id
                """, Map.of("id", unidadId), rs -> null);
    }
}
