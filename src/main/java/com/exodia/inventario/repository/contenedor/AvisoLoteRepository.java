package com.exodia.inventario.repository.contenedor;

import com.exodia.inventario.domain.enums.NivelVencimiento;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class AvisoLoteRepository {
    private final JdbcTemplate jdbc;

    public record Saldo(long loteId, long productoId, String numeroLote, LocalDate vence, String bodega,
                        String unidad, BigDecimal cantidad) {}

    public List<Saldo> porVencer(long empresaId, LocalDate desde, LocalDate hasta) {
        return jdbc.query("""
                SELECT l.id, l.producto_id, l.numero_lote, COALESCE(l.fecha_vencimiento, c.fecha_vencimiento) AS vence,
                       b.nombre AS bodega, COALESCE(NULLIF(u.abreviatura, ''), u.codigo) AS unidad, SUM(o.cantidad) AS cantidad
                FROM inv_lotes l
                JOIN inv_contenedores c ON c.lote_id = l.id
                JOIN inv_operaciones o ON o.contenedor_id = c.id AND o.activo
                JOIN inv_bodegas b ON b.id = o.bodega_id
                JOIN inv_unidades u ON u.id = o.unidad_id
                WHERE l.empresa_id = ? AND COALESCE(l.fecha_vencimiento, c.fecha_vencimiento) BETWEEN ? AND ?
                GROUP BY l.id, vence, b.id, u.id
                HAVING SUM(o.cantidad) > 0
                ORDER BY l.id, vence, b.nombre
                """, (rs, i) -> new Saldo(rs.getLong("id"), rs.getLong("producto_id"), rs.getString("numero_lote"),
                rs.getObject("vence", LocalDate.class), rs.getString("bodega"), rs.getString("unidad"),
                rs.getBigDecimal("cantidad")), empresaId, desde, hasta);
    }

    public boolean reservarAviso(long empresaId, long loteId, NivelVencimiento nivel, LocalDate fecha) {
        return jdbc.update("INSERT INTO inv_avisos_lote (empresa_id, lote_id, nivel, fecha) VALUES (?, ?, ?, ?) "
                + "ON CONFLICT DO NOTHING", empresaId, loteId, nivel.name(), fecha) == 1;
    }
}
