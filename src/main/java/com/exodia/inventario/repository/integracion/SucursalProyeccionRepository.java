package com.exodia.inventario.repository.integracion;

import com.exodia.inventario.domain.enums.EstadoSucursal;
import com.exodia.inventario.domain.vo.Sucursal;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class SucursalProyeccionRepository {

    public record Fila(Sucursal sucursal, boolean vigente) {}

    private static final RowMapper<Fila> FILA = (rs, n) -> new Fila(new Sucursal(rs.getLong("id"),
            rs.getString("codigo"), rs.getString("nombre"), rs.getBoolean("es_casa_matriz"),
            EstadoSucursal.valueOf(rs.getString("estado")), rs.getLong("version")), rs.getBoolean("vigente"));

    private final JdbcTemplate jdbc;

    public List<Fila> listar(long empresaId, Duration vigencia) {
        return jdbc.query("""
                SELECT id, codigo, nombre, es_casa_matriz, estado, version,
                       sincronizada_en > clock_timestamp() - (? * INTERVAL '1 millisecond') AS vigente
                FROM inv_sucursales WHERE empresa_id = ?
                """, FILA, vigencia.toMillis(), empresaId);
    }

    /** Una versión menor que la aplicada no cambia la fila. */
    public void guardar(long empresaId, Sucursal s) {
        jdbc.update("""
                INSERT INTO inv_sucursales AS p
                    (empresa_id, id, codigo, nombre, es_casa_matriz, estado, version, sincronizada_en)
                VALUES (?, ?, ?, ?, ?, ?, ?, clock_timestamp())
                ON CONFLICT (empresa_id, id) DO UPDATE SET codigo = EXCLUDED.codigo, nombre = EXCLUDED.nombre,
                    es_casa_matriz = EXCLUDED.es_casa_matriz, estado = EXCLUDED.estado,
                    version = EXCLUDED.version, sincronizada_en = EXCLUDED.sincronizada_en
                WHERE p.version <= EXCLUDED.version
                """, empresaId, s.id(), s.codigo(), s.nombre(), s.esCasaMatriz(), s.estado().name(), s.version());
    }
}
