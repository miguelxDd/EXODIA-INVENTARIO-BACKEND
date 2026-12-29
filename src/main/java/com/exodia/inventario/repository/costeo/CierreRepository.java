package com.exodia.inventario.repository.costeo;

import java.util.Set;
import com.exodia.inventario.repository.projection.ExistenciaCorte;
import com.exodia.inventario.repository.projection.TramoConsulta;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Types;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class CierreRepository {

    private static final String INVENTARIO = """
            WITH filas AS (
                SELECT producto_id, unidad_id, SUM(cantidad) AS cantidad, MAX(costo_unitario) AS costo
                FROM inv_cierre_lineas
                WHERE cierre_id = :c AND (NOT :filtra OR bodega_id IN (:bs))
                GROUP BY producto_id, unidad_id
                HAVING SUM(cantidad) > 0.000001
            )
            """;

    private final NamedParameterJdbcTemplate jdbc;

    public record Cierre(long id, int ejercicio, LocalDate fechaCorte, String comentarios, OffsetDateTime creadoEn,
                         Long creadoPor) {}

    public record Linea(long productoId, Long bodegaId, long unidadId, BigDecimal cantidad,
                        BigDecimal cantidadKardex, BigDecimal diferencia, BigDecimal costoUnitario,
                        BigDecimal importeDiferencia, String motivo) {}

    public record Conteo(long id, String numero, String estado, LocalDate fecha, long bodegaId, boolean usado) {}

    public record Diferencia(long productoId, long bodegaId, BigDecimal cantidad, BigDecimal posterior,
                             BigDecimal importe) {}

    public Optional<Conteo> conteo(long empresaId, long conteoId) {
        return jdbc.query("""
                SELECT c.id, c.estado, (c.fecha_conteo AT TIME ZONE 'America/El_Salvador')::date, c.bodega_id,
                       EXISTS (SELECT 1 FROM inv_cierre_conteos x WHERE x.conteo_id = c.id), c.numero_conteo
                FROM inv_conteos_fisicos c WHERE c.empresa_id = :e AND c.id = :id
                """, Map.of("e", empresaId, "id", conteoId), (rs, i) -> new Conteo(rs.getLong(1), rs.getString(6), rs.getString(2),
                rs.getDate(3).toLocalDate(), rs.getLong(4), rs.getBoolean(5))).stream().findFirst();
    }

    /** Cambio aplicado después del conteo, sobre algo contado, que la fecha de corte ya incluye. */
    public Optional<String> cambioDeUnidadPosterior(long empresaId, long conteoId, LocalDate corte) {
        return jdbc.queryForList("""
                SELECT u.numero FROM inv_cambios_unidad u
                JOIN inv_conteos_fisicos k ON k.id = :c AND k.empresa_id = u.empresa_id
                WHERE u.empresa_id = :e AND u.aplicado_en > k.modificado_en
                  AND (u.aplicado_en AT TIME ZONE 'America/El_Salvador')::date <= :f
                  AND EXISTS (SELECT 1 FROM inv_conteo_lineas l JOIN inv_contenedores n ON n.id = l.contenedor_id
                              WHERE l.conteo_fisico_id = k.id AND n.producto_id = u.producto_id)
                ORDER BY u.aplicado_en
                """, Map.of("e", empresaId, "c", conteoId, "f", corte), String.class).stream().findFirst();
    }

    public List<Long> productosConCosto(long empresaId) {
        return jdbc.queryForList("SELECT producto_id FROM inv_costos_producto WHERE empresa_id = :e",
                Map.of("e", empresaId), Long.class);
    }

    public long unidadBase(long empresaId, long productoId) {
        return jdbc.queryForObject("SELECT unidad_id FROM inv_costos_producto WHERE empresa_id = :e AND producto_id = :p",
                Map.of("e", empresaId, "p", productoId), Long.class);
    }

    /** Contenedores con existencia a la fecha que ningún conteo incluyó. */
    public List<String> sinContar(long empresaId, LocalDate fecha, Collection<Long> conteoIds) {
        return jdbc.queryForList("""
                SELECT o.codigo_barras FROM inv_operaciones o
                WHERE o.empresa_id = :e AND o.activo
                  AND (o.fecha_operacion AT TIME ZONE 'America/El_Salvador')::date <= :f
                  AND NOT EXISTS (SELECT 1 FROM inv_conteo_lineas l
                                  WHERE l.contenedor_id = o.contenedor_id AND l.conteo_fisico_id IN (:ids))
                GROUP BY o.contenedor_id, o.codigo_barras
                HAVING SUM(o.cantidad) > 0
                ORDER BY o.codigo_barras
                """, Map.of("e", empresaId, "f", fecha, "ids", conteoIds), String.class);
    }

    public List<Diferencia> diferencias(long empresaId, LocalDate fechaCorte, Collection<Long> conteoIds) {
        return jdbc.query("""
                SELECT c.producto_id, c.bodega_id, SUM(c.cantidad),
                       COALESCE(SUM(c.cantidad) FILTER (WHERE c.fecha > :f), 0), SUM(c.importe)
                FROM inv_costos_operacion c JOIN inv_operaciones o ON o.id = c.operacion_id
                WHERE c.empresa_id = :e AND o.tipo_referencia = 'CONTEO_FISICO' AND o.referencia_id IN (:ids)
                GROUP BY c.producto_id, c.bodega_id
                """, Map.of("e", empresaId, "f", fechaCorte, "ids", conteoIds), (rs, i) -> new Diferencia(
                rs.getLong(1), rs.getLong(2), rs.getBigDecimal(3), rs.getBigDecimal(4), rs.getBigDecimal(5)));
    }

    public long insertar(long empresaId, int ejercicio, LocalDate fechaCorte, String comentarios, Long usuario,
                         Collection<Long> conteoIds, List<Linea> lineas) {
        Long id = jdbc.queryForObject("""
                INSERT INTO inv_cierres (empresa_id, ejercicio, fecha_corte, comentarios, creado_por)
                VALUES (:e, :a, :f, :c, :u) RETURNING id
                """, new MapSqlParameterSource("e", empresaId).addValue("a", ejercicio).addValue("f", fechaCorte)
                .addValue("c", comentarios, Types.VARCHAR).addValue("u", usuario, Types.BIGINT), Long.class);
        conteoIds.forEach(conteo -> jdbc.update("INSERT INTO inv_cierre_conteos VALUES (:c, :n)",
                Map.of("c", id, "n", conteo)));
        lineas.forEach(l -> jdbc.update("""
                INSERT INTO inv_cierre_lineas (cierre_id, producto_id, bodega_id, unidad_id, cantidad,
                    cantidad_kardex, diferencia, costo_unitario, importe_diferencia, motivo)
                VALUES (:c, :p, :b, :u, :q, :k, :d, :cu, :i, :m)
                """, new MapSqlParameterSource("c", id).addValue("p", l.productoId())
                .addValue("b", l.bodegaId(), Types.BIGINT).addValue("u", l.unidadId()).addValue("q", l.cantidad())
                .addValue("k", l.cantidadKardex()).addValue("d", l.diferencia()).addValue("cu", l.costoUnitario())
                .addValue("i", l.importeDiferencia()).addValue("m", l.motivo(), Types.VARCHAR)));
        return id;
    }

    public boolean existeEjercicio(long empresaId, int ejercicio) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM inv_cierres WHERE empresa_id = :e AND ejercicio = :a)",
                Map.of("e", empresaId, "a", ejercicio), Boolean.class));
    }

    public List<Cierre> listar(long empresaId) {
        return cierres("", new MapSqlParameterSource("e", empresaId));
    }

    public Optional<Cierre> buscar(long empresaId, long id) {
        return cierres(" AND id = :id", new MapSqlParameterSource("e", empresaId).addValue("id", id))
                .stream().findFirst();
    }

    private List<Cierre> cierres(String filtro, MapSqlParameterSource parametros) {
        return jdbc.query("SELECT * FROM inv_cierres WHERE empresa_id = :e" + filtro + " ORDER BY ejercicio DESC",
                parametros, (rs, i) -> new Cierre(rs.getLong("id"), rs.getInt("ejercicio"),
                        rs.getDate("fecha_corte").toLocalDate(), rs.getString("comentarios"),
                        rs.getObject("creado_en", OffsetDateTime.class), rs.getObject("creado_por", Long.class)));
    }

    public List<Linea> lineas(long cierreId) {
        return jdbc.query("""
                SELECT producto_id, bodega_id, unidad_id, trim_scale(cantidad), trim_scale(cantidad_kardex),
                       trim_scale(diferencia), trim_scale(costo_unitario), trim_scale(importe_diferencia), motivo
                FROM inv_cierre_lineas WHERE cierre_id = :c ORDER BY producto_id, bodega_id
                """, Map.of("c", cierreId), (rs, i) -> new Linea(rs.getLong(1), rs.getObject(2, Long.class),
                rs.getLong(3), rs.getBigDecimal(4), rs.getBigDecimal(5), rs.getBigDecimal(6), rs.getBigDecimal(7),
                rs.getBigDecimal(8), rs.getString(9)));
    }

    public Optional<Long> porFecha(long empresaId, LocalDate fechaCorte) {
        return jdbc.queryForList("SELECT id FROM inv_cierres WHERE empresa_id = :e AND fecha_corte = :f",
                Map.of("e", empresaId, "f", fechaCorte), Long.class).stream().findFirst();
    }

    public List<ExistenciaCorte> inventario(long cierreId, Set<Long> bodegas, TramoConsulta tramo) {
        return jdbc.query(INVENTARIO + """
                SELECT producto_id, unidad_id, trim_scale(cantidad), trim_scale(costo) FROM filas
                ORDER BY producto_id LIMIT :limite OFFSET :salto
                """, parametros(cierreId, bodegas).addValue("limite", tramo.limite()).addValue("salto", tramo.salto()),
                (rs, i) -> new ExistenciaCorte(rs.getLong(1), bodegas.size() == 1 ? bodegas.iterator().next() : null, rs.getLong(2), rs.getBigDecimal(3),
                        rs.getBigDecimal(4), BigDecimal.ZERO));
    }

    public long contarInventario(long cierreId, Set<Long> bodegas) {
        return jdbc.queryForObject(INVENTARIO + "SELECT count(*) FROM filas", parametros(cierreId, bodegas),
                Long.class);
    }

    private MapSqlParameterSource parametros(long cierreId, Set<Long> bodegas) {
        return new MapSqlParameterSource("c", cierreId).addValue("filtra", !bodegas.isEmpty())
                .addValue("bs", bodegas.isEmpty() ? Set.of(-1L) : bodegas);
    }
}
