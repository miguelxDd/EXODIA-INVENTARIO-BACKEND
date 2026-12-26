package com.exodia.inventario.repository.costeo;

import com.exodia.inventario.domain.enums.ReferenciaRespaldo;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class RespaldoRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public record Respaldo(String tipoDocumento, String numeroDocumento, LocalDate fechaDocumento, Long terceroId) {}

    public boolean insertar(long empresaId, ReferenciaRespaldo tipo, long referenciaId, Respaldo respaldo,
                            String terceroNombre, String terceroPais, Long usuario) {
        var p = new MapSqlParameterSource()
                .addValue("e", empresaId).addValue("t", tipo.name()).addValue("r", referenciaId)
                .addValue("td", respaldo.tipoDocumento()).addValue("nd", respaldo.numeroDocumento())
                .addValue("fd", respaldo.fechaDocumento()).addValue("ti", respaldo.terceroId())
                .addValue("tn", terceroNombre).addValue("tp", terceroPais).addValue("u", usuario);
        return jdbc.update("""
                INSERT INTO inv_documentos_respaldo (empresa_id, tipo_referencia, referencia_id, tipo_documento,
                    numero_documento, fecha_documento, tercero_id, tercero_nombre, tercero_pais, creado_por)
                VALUES (:e, :t, :r, :td, :nd, :fd, :ti, :tn, :tp, :u)
                ON CONFLICT DO NOTHING
                """, p) == 1;
    }

    public Optional<Respaldo> buscar(long empresaId, ReferenciaRespaldo tipo, long referenciaId) {
        return jdbc.query("""
                SELECT tipo_documento, numero_documento, fecha_documento, tercero_id FROM inv_documentos_respaldo
                WHERE empresa_id = :e AND tipo_referencia = :t AND referencia_id = :r
                """, Map.of("e", empresaId, "t", tipo.name(), "r", referenciaId),
                (rs, i) -> new Respaldo(rs.getString(1), rs.getString(2),
                        rs.getDate(3) == null ? null : rs.getDate(3).toLocalDate(),
                        rs.getObject(4) == null ? null : rs.getLong(4)))
                .stream().findFirst();
    }

    public boolean existeMovimiento(long empresaId, ReferenciaRespaldo tipo, long referenciaId) {
        String consulta = switch (tipo) {
            case MERMA -> "SELECT 1 FROM inv_registros_merma WHERE empresa_id = :e AND id = :r";
            case VENTA -> "SELECT 1 FROM inv_salidas_venta WHERE empresa_id = :e AND venta_id = :r";
            default -> "SELECT 1 FROM inv_operaciones WHERE empresa_id = :e AND tipo_referencia = '"
                    + tipo.name() + "' AND referencia_id = :r";
        };
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS (" + consulta + ")",
                Map.of("e", empresaId, "r", referenciaId), Boolean.class));
    }
}
