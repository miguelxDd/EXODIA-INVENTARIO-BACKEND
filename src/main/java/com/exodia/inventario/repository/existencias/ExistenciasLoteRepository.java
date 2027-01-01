package com.exodia.inventario.repository.existencias;

import java.util.Set;
import com.exodia.inventario.domain.politica.almacen.PoliticaZonas;
import com.exodia.inventario.repository.projection.ExistenciaLote;
import com.exodia.inventario.repository.projection.FiltroPorLote;
import com.exodia.inventario.repository.projection.TotalExistenciaLote;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class ExistenciasLoteRepository {

    private final NamedParameterJdbcTemplate jdbc;
    private final PoliticaZonas zonas;

    public List<ExistenciaLote> buscar(Long empresaId, FiltroPorLote filtro, Set<Long> bodegas, LocalDate hoy,
                                       int limite, long salto) {
        var parametros = parametros(empresaId, filtro, bodegas, hoy).addValue("limite", limite).addValue("salto", salto);
        String sql = filas(filtro, bodegas) + """
                SELECT f.*, b.nombre AS bodega_nombre, u.nombre AS unidad_nombre
                FROM filas f
                JOIN inv_bodegas b ON b.id = f.bodega_id
                JOIN inv_unidades u ON u.id = f.unidad_id
                ORDER BY f.fecha_vencimiento NULLS LAST, f.numero_lote, f.lote_id, f.bodega_id, f.unidad_id
                LIMIT :limite OFFSET :salto
                """;
        return jdbc.query(sql, parametros, new DataClassRowMapper<>(ExistenciaLote.class));
    }

    public List<TotalExistenciaLote> totales(Long empresaId, FiltroPorLote filtro, Set<Long> bodegas, LocalDate hoy) {
        String sql = filas(filtro, bodegas) + """
                SELECT f.unidad_id, u.nombre AS unidad_nombre, COUNT(*) AS filas, SUM(f.saldo) AS saldo,
                       SUM(f.reservado) AS reservado, SUM(f.disponible) AS disponible, SUM(f.valor) AS valor,
                       SUM(f.consignado) AS consignado
                FROM filas f
                JOIN inv_unidades u ON u.id = f.unidad_id
                GROUP BY f.unidad_id, u.nombre
                ORDER BY u.nombre, f.unidad_id
                """;
        return jdbc.query(sql, parametros(empresaId, filtro, bodegas, hoy),
                new DataClassRowMapper<>(TotalExistenciaLote.class));
    }

    private static String filas(FiltroPorLote filtro, Set<Long> bodegas) {
        var contenedores = new StringBuilder("c.lote_id IS NOT NULL");
        if (!filtro.loteIds().isEmpty()) contenedores.append(" AND c.lote_id IN (:loteIds)");
        if (filtro.productoId() != null) contenedores.append(" AND c.producto_id = :productoId");
        if (filtro.bodegaId() != null) contenedores.append(" AND c.bodega_id = :bodegaId");
        if (!bodegas.isEmpty()) contenedores.append(" AND c.bodega_id IN (:bodegas)");
        if (filtro.numeroLote() != null) {
            contenedores.append(" AND POSITION(LOWER(:numeroLote) IN LOWER(l.numero_lote)) > 0");
        }
        var grupos = new StringBuilder("true");
        if (!filtro.incluirAgotados()) grupos.append(" AND g.saldo <> 0");
        if (filtro.estado() != null) {
            grupos.append(switch (filtro.estado()) {
                case VIGENTE -> " AND g.fecha_vencimiento > :limiteAviso";
                case POR_VENCER -> " AND g.fecha_vencimiento BETWEEN :hoy AND :limiteAviso";
                case VENCIDO -> " AND g.fecha_vencimiento < :hoy";
                case SIN_VENCIMIENTO -> " AND g.fecha_vencimiento IS NULL";
            });
        }
        return "WITH " + ExistenciasRepository.CONTENEDORES.formatted(contenedores) + """
                , grupo AS (
                    SELECT c.lote_id, l.numero_lote, c.producto_id, c.bodega_id, c.unidad_id,
                           SUM(c.saldo) AS saldo,
                           SUM(CASE WHEN c.vendible THEN LEAST(c.reservado, c.saldo) ELSE 0 END) AS reservado,
                           SUM(CASE WHEN c.vendible THEN GREATEST(c.saldo - c.reservado, 0) ELSE 0 END) AS disponible,
                           SUM(c.saldo * c.precio_unitario) AS valor,
                           SUM(CASE WHEN c.consignante_id IS NULL THEN 0 ELSE c.saldo END) AS consignado,
                           COALESCE(l.fecha_vencimiento, MIN(c.fecha_vencimiento)) AS fecha_vencimiento,
                           COUNT(*) FILTER (WHERE c.saldo <> 0) AS contenedores
                    FROM cont c
                    JOIN inv_lotes l ON l.id = c.lote_id
                    GROUP BY c.lote_id, l.id, c.producto_id, c.bodega_id, c.unidad_id
                ),
                filas AS (SELECT g.* FROM grupo g WHERE %s)
                """.formatted(grupos);
    }

    private MapSqlParameterSource parametros(Long empresaId, FiltroPorLote filtro, Set<Long> bodegas,
                                             LocalDate hoy) {
        return new MapSqlParameterSource("empresaId", empresaId)
                .addValue("hoy", hoy)
                .addValue("zonasSinDespacho", zonas.sinDespacho().stream().map(Enum::name).toList())
                .addValue("limiteAviso", hoy.plusDays(filtro.diasAviso()))
                .addValue("loteIds", filtro.loteIds())
                .addValue("productoId", filtro.productoId())
                .addValue("bodegaId", filtro.bodegaId())
                .addValue("bodegas", bodegas)
                .addValue("numeroLote", filtro.numeroLote());
    }
}
