package com.exodia.inventario.repository.existencias;

import com.exodia.sesion.FechaNegocio;
import com.exodia.inventario.domain.politica.almacen.PoliticaZonas;
import com.exodia.inventario.repository.projection.ContenedorExistencia;
import com.exodia.inventario.repository.projection.GrupoExistencia;
import com.exodia.inventario.repository.projection.MovimientoExistencia;
import com.exodia.inventario.repository.projection.SaldoUbicacion;
import com.exodia.inventario.repository.projection.TotalExistencias;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class ExistenciasRepository {

    static final String CONTENEDORES = """
            cont AS (
                SELECT c.id, c.codigo_barras, c.producto_id, c.unidad_id, c.bodega_id, c.ubicacion_id, c.lote_id,
                       c.numero_lote, c.fecha_vencimiento, c.creado_en, c.precio_unitario, c.sscc, c.consignante_id,
                       ec.codigo AS estado,
                       (ec.permite_picking AND (u.tipo_zona IS NULL OR u.tipo_zona NOT IN (:zonasSinDespacho))
                        AND (l.id IS NULL OR l.estado = 'ACTIVO')
                        AND (c.fecha_vencimiento IS NULL OR c.fecha_vencimiento >= :hoy)) AS vendible,
                       COALESCE(k.saldo, 0) AS saldo, COALESCE(r.reservado, 0) AS reservado
                FROM inv_contenedores c
                JOIN inv_estados_contenedor ec ON ec.id = c.estado_id
                LEFT JOIN inv_lotes l ON l.id = c.lote_id
                LEFT JOIN inv_ubicaciones u ON u.id = c.ubicacion_id
                LEFT JOIN LATERAL (SELECT SUM(o.cantidad) AS saldo FROM inv_operaciones o
                                   WHERE o.contenedor_id = c.id AND o.activo) k ON true
                LEFT JOIN LATERAL (SELECT SUM(cantidad_reservada - cantidad_cumplida) AS reservado FROM inv_reservas
                                   WHERE contenedor_id = c.id AND estado IN ('PENDIENTE', 'PARCIAL')) r ON true
                WHERE c.empresa_id = :empresaId AND c.activo AND (%s)
            )
            """;

    private static final String EXISTENCIAS = """
            WITH %s,
            existencia AS (
                SELECT id AS contenedor_id, producto_id, unidad_id, lote_id, numero_lote, fecha_vencimiento,
                       saldo,
                       CASE WHEN consignante_id IS NULL THEN 0 ELSE saldo END AS consignado,
                       CASE WHEN vendible THEN LEAST(reservado, saldo) ELSE 0 END AS reservado,
                       CASE WHEN vendible THEN 0 ELSE saldo END AS no_disponible,
                       CASE WHEN vendible THEN GREATEST(saldo - reservado, 0) ELSE 0 END AS disponible,
                       0::numeric AS en_transito
                FROM cont WHERE saldo <> 0
                UNION ALL
                SELECT NULL, c.producto_id, c.unidad_id, c.lote_id, c.numero_lote, c.fecha_vencimiento,
                       0, 0, 0, 0, 0, tc.cantidad - tc.cantidad_recibida
                FROM inv_transferencia_contenedores tc
                JOIN inv_transferencias t ON t.id = tc.transferencia_id
                JOIN inv_estados_transferencia et ON et.id = t.estado_id
                JOIN inv_contenedores c ON c.id = tc.contenedor_id
                WHERE t.empresa_id = :empresaId AND et.codigo IN ('DESPACHADO', 'EN_TRANSITO', 'RECIBIDO_PARCIAL')
                  AND tc.cantidad > tc.cantidad_recibida AND (%s)
            )
            """;

    private static final String SUMAS = """
            SUM(saldo) AS saldo, SUM(reservado) AS reservado, SUM(no_disponible) AS no_disponible,
            SUM(disponible) AS disponible, SUM(en_transito) AS en_transito, SUM(consignado) AS consignado,
            COUNT(DISTINCT contenedor_id) AS contenedores, MIN(fecha_vencimiento) AS vencimiento
            """;

    private final NamedParameterJdbcTemplate jdbc;
    private final PoliticaZonas zonas;

    private MapSqlParameterSource parametros(Long empresaId, FiltroExistencias filtro) {
        return new MapSqlParameterSource("empresaId", empresaId)
                .addValue("alcanceId", filtro.alcanceId())
                .addValue("hoy", FechaNegocio.hoy())
                .addValue("zonasSinDespacho", zonas.sinDespacho().stream().map(Enum::name).toList());
    }

    private static String existencias(FiltroExistencias filtro) {
        return EXISTENCIAS.formatted(CONTENEDORES.formatted(filtro.contenedores()),
                filtro.transito() == null ? "false" : filtro.transito());
    }

    public TotalExistencias totales(Long empresaId, FiltroExistencias filtro, int diasCritico, int diasAlerta) {
        var p = parametros(empresaId, filtro);
        p.addValue("critico", FechaNegocio.hoy().plusDays(diasCritico));
        p.addValue("alerta", FechaNegocio.hoy().plusDays(diasAlerta));
        String sql = existencias(filtro) + """
                SELECT COUNT(DISTINCT producto_id) AS productos,
                       COUNT(DISTINCT (producto_id, numero_lote)) FILTER (WHERE numero_lote IS NOT NULL) AS lotes,
                       COUNT(DISTINCT contenedor_id) AS contenedores,
                       COALESCE(SUM(saldo), 0) AS saldo, COALESCE(SUM(reservado), 0) AS reservado,
                       COALESCE(SUM(no_disponible), 0) AS no_disponible, COALESCE(SUM(disponible), 0) AS disponible,
                       COALESCE(SUM(en_transito), 0) AS en_transito,
                       COALESCE(SUM(consignado), 0) AS consignado,
                       COUNT(contenedor_id) FILTER (WHERE fecha_vencimiento < :hoy) AS vencidos,
                       COUNT(contenedor_id) FILTER (WHERE fecha_vencimiento >= :hoy AND fecha_vencimiento <= :critico) AS criticos,
                       COUNT(contenedor_id) FILTER (WHERE fecha_vencimiento > :critico AND fecha_vencimiento <= :alerta) AS proximos,
                       COUNT(contenedor_id) FILTER (WHERE fecha_vencimiento > :alerta) AS vigentes,
                       COUNT(contenedor_id) FILTER (WHERE fecha_vencimiento IS NULL) AS sin_vencimiento
                FROM existencia
                """;
        return jdbc.queryForObject(sql, p, (rs, i) -> new TotalExistencias(rs.getLong("productos"),
                rs.getLong("lotes"), rs.getLong("contenedores"), rs.getBigDecimal("saldo"),
                rs.getBigDecimal("reservado"), rs.getBigDecimal("no_disponible"), rs.getBigDecimal("disponible"),
                rs.getBigDecimal("en_transito"), rs.getLong("vencidos"), rs.getLong("criticos"),
                rs.getLong("proximos"), rs.getLong("vigentes"), rs.getLong("sin_vencimiento"), rs.getBigDecimal("consignado")));
    }

    public List<GrupoExistencia> productos(Long empresaId, FiltroExistencias filtro, int limite, long salto) {
        var p = parametros(empresaId, filtro);
        p.addValue("limite", limite).addValue("salto", salto);
        String sql = existencias(filtro) + """
                , grupo AS (
                    SELECT producto_id, unidad_id, %s FROM existencia GROUP BY producto_id, unidad_id
                )
                SELECT g.*, u.abreviatura, NULL::bigint AS lote_id, NULL::varchar AS numero_lote,
                       COUNT(*) OVER () AS filas
                FROM grupo g JOIN inv_unidades u ON u.id = g.unidad_id
                ORDER BY producto_id, unidad_id LIMIT :limite OFFSET :salto
                """.formatted(SUMAS);
        return jdbc.query(sql, p, (rs, i) -> grupo(rs, rs.getLong("filas")));
    }

    public List<GrupoExistencia> lotes(Long empresaId, FiltroExistencias filtro, Collection<Long> productoIds) {
        if (productoIds.isEmpty()) return List.of();
        var p = parametros(empresaId, filtro);
        p.addValue("productos", productoIds);
        String sql = existencias(filtro) + """
                , grupo AS (
                    SELECT producto_id, unidad_id, lote_id, numero_lote, %s FROM existencia
                    WHERE producto_id IN (:productos)
                    GROUP BY producto_id, unidad_id, lote_id, numero_lote
                )
                SELECT g.*, u.abreviatura FROM grupo g JOIN inv_unidades u ON u.id = g.unidad_id
                ORDER BY producto_id, unidad_id, vencimiento NULLS LAST, numero_lote NULLS LAST
                """.formatted(SUMAS);
        return jdbc.query(sql, p, (rs, i) -> grupo(rs, 0));
    }

    private static GrupoExistencia grupo(ResultSet rs, long filas) throws SQLException {
        return new GrupoExistencia(rs.getLong("producto_id"), rs.getLong("unidad_id"), rs.getString("abreviatura"),
                entero(rs, "lote_id"), rs.getString("numero_lote"), fecha(rs, "vencimiento"),
                rs.getBigDecimal("saldo"), rs.getBigDecimal("reservado"), rs.getBigDecimal("no_disponible"),
                rs.getBigDecimal("disponible"), rs.getBigDecimal("en_transito"), rs.getLong("contenedores"), filas, rs.getBigDecimal("consignado"));
    }

    public List<ContenedorExistencia> contenedores(Long empresaId, FiltroExistencias filtro, boolean incluirVacios,
                                                   int limite, long salto) {
        var p = parametros(empresaId, filtro);
        p.addValue("limite", limite).addValue("salto", salto).addValue("vacios", incluirVacios);
        String sql = "WITH " + CONTENEDORES.formatted(filtro.contenedores()) + """
                SELECT c.*, u.codigo AS ubicacion_codigo, n.codigo AS nodo_codigo, COUNT(*) OVER () AS filas
                FROM cont c
                JOIN inv_ubicaciones u ON u.id = c.ubicacion_id
                LEFT JOIN inv_nodos_estructura n ON n.id = u.nodo_id
                WHERE :vacios OR c.saldo <> 0
                ORDER BY c.producto_id, c.fecha_vencimiento NULLS LAST, c.id LIMIT :limite OFFSET :salto
                """;
        return jdbc.query(sql, p, (rs, i) -> new ContenedorExistencia(rs.getLong("id"), rs.getString("codigo_barras"),
                rs.getLong("producto_id"), rs.getLong("unidad_id"), entero(rs, "lote_id"),
                rs.getString("numero_lote"), fecha(rs, "fecha_vencimiento"), rs.getString("estado"),
                rs.getBoolean("vendible"), rs.getBigDecimal("saldo"), rs.getBigDecimal("reservado"),
                rs.getLong("bodega_id"), rs.getLong("ubicacion_id"), rs.getString("ubicacion_codigo"),
                rs.getString("nodo_codigo"), rs.getLong("filas"), rs.getString("sscc"),
                rs.getObject("consignante_id", Long.class)));
    }

    public List<SaldoUbicacion> saldosPorUbicacion(Long empresaId, FiltroExistencias filtro) {
        String sql = "WITH " + CONTENEDORES.formatted(filtro.contenedores()) + """
                SELECT c.ubicacion_id, u.nodo_id, c.producto_id, COUNT(*) AS contenedores, SUM(c.saldo) AS saldo
                FROM cont c JOIN inv_ubicaciones u ON u.id = c.ubicacion_id
                WHERE c.saldo <> 0
                GROUP BY c.ubicacion_id, u.nodo_id, c.producto_id
                """;
        return jdbc.query(sql, parametros(empresaId, filtro), (rs, i) -> new SaldoUbicacion(rs.getLong("ubicacion_id"),
                entero(rs, "nodo_id"), rs.getLong("producto_id"), rs.getLong("contenedores"),
                rs.getBigDecimal("saldo")));
    }

    public List<MovimientoExistencia> movimientos(Long empresaId, FiltroExistencias filtro, boolean ascendente,
                                                  int limite, long salto) {
        var p = parametros(empresaId, filtro);
        p.addValue("limite", limite).addValue("salto", salto);
        String sentido = ascendente ? "ASC" : "DESC";
        String sql = """
                SELECT o.id, o.fecha_operacion, t.codigo AS tipo, o.cantidad, o.contenedor_id, o.codigo_barras,
                       o.producto_id, o.numero_lote, o.ubicacion_id, o.tipo_referencia, o.referencia_id,
                       o.referencia_linea_id, o.creado_por, COUNT(*) OVER () AS filas
                FROM inv_operaciones o
                JOIN inv_contenedores c ON c.id = o.contenedor_id
                JOIN inv_tipos_operacion t ON t.id = o.tipo_operacion_id
                WHERE o.empresa_id = :empresaId AND o.activo AND (%s)
                ORDER BY o.fecha_operacion %s, o.id %s LIMIT :limite OFFSET :salto
                """.formatted(filtro.movimientos(), sentido, sentido);
        return jdbc.query(sql, p, (rs, i) -> new MovimientoExistencia(rs.getLong("id"),
                rs.getObject("fecha_operacion", OffsetDateTime.class), rs.getString("tipo"),
                rs.getBigDecimal("cantidad"), rs.getLong("contenedor_id"), rs.getString("codigo_barras"),
                rs.getLong("producto_id"), rs.getString("numero_lote"), rs.getLong("ubicacion_id"),
                rs.getString("tipo_referencia"), entero(rs, "referencia_id"), entero(rs, "referencia_linea_id"),
                rs.getLong("filas"), entero(rs, "creado_por")));
    }

    public boolean hayContenedores(Long empresaId, FiltroExistencias filtro) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM inv_contenedores c WHERE c.empresa_id = :empresaId AND ("
                        + filtro.contenedores() + "))", parametros(empresaId, filtro), Boolean.class));
    }

    private static Long entero(ResultSet rs, String columna) throws SQLException {
        long valor = rs.getLong(columna);
        return rs.wasNull() ? null : valor;
    }

    private static LocalDate fecha(ResultSet rs, String columna) throws SQLException {
        return rs.getObject(columna, LocalDate.class);
    }
}
