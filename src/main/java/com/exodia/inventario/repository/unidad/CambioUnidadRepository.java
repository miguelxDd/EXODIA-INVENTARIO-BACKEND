package com.exodia.inventario.repository.unidad;

import com.exodia.inventario.domain.enums.EstadoCambioUnidad;
import com.exodia.inventario.domain.servicio.HistorialCambiosUnidad;
import com.exodia.inventario.domain.vo.Equivalencia;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Types;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class CambioUnidadRepository implements HistorialCambiosUnidad {

    private final NamedParameterJdbcTemplate jdbc;

    public record CambioUnidad(long id, UUID cambioId, long productoId, long unidadAnteriorId, long unidadNuevaId,
                               Equivalencia factor, int decimales, String numero, EstadoCambioUnidad estado,
                               String huella, String resultado) {

        public CambioUnidad conNumero(String asignado) {
            return new CambioUnidad(id, cambioId, productoId, unidadAnteriorId, unidadNuevaId, factor, decimales,
                    asignado, estado, huella, resultado);
        }
    }

    public record Nuevo(long empresaId, UUID cambioId, long productoId, long unidadAnteriorId, long unidadNuevaId,
                        Equivalencia factor, int decimales, String huella,
                        String resultado, Long usuario) {}

    /** Espera a las transacciones que ya movieron el producto y retiene a las que lleguen. */
    public void bloquearProducto(long empresaId, long productoId) {
        jdbc.query("SELECT pg_advisory_xact_lock(hashtextextended(:clave, 0))",
                Map.of("clave", "inv-bloqueo:" + empresaId + ":" + productoId), rs -> null);
    }

    /** Número del cambio que retiene el producto, o «en preparación» mientras no lo tiene; si está libre, queda tomado el candado compartido. */
    public Optional<String> retenidoPor(long empresaId, long productoId) {
        return Optional.ofNullable(jdbc.queryForObject("SELECT inv_candado_producto(:e, :p)",
                Map.of("e", empresaId, "p", productoId), String.class));
    }

    public Optional<CambioUnidad> buscar(long empresaId, UUID cambioId) {
        return buscar(empresaId, cambioId, "");
    }

    public Optional<CambioUnidad> buscarParaActualizar(long empresaId, UUID cambioId) {
        return buscar(empresaId, cambioId, " FOR UPDATE");
    }

    private Optional<CambioUnidad> buscar(long empresaId, UUID cambioId, String bloqueo) {
        return jdbc.query("SELECT * FROM inv_cambios_unidad WHERE empresa_id = :e AND cambio_id = :c" + bloqueo,
                Map.of("e", empresaId, "c", cambioId), (rs, i) -> new CambioUnidad(rs.getLong("id"),
                        rs.getObject("cambio_id", UUID.class), rs.getLong("producto_id"),
                        rs.getLong("unidad_anterior_id"), rs.getLong("unidad_nueva_id"),
                        new Equivalencia(rs.getBigDecimal("factor_numerador"),
                                rs.getBigDecimal("factor_denominador")),
                        rs.getInt("decimales"), rs.getString("numero"),
                        EstadoCambioUnidad.valueOf(rs.getString("estado")), rs.getString("huella"),
                        rs.getString("resultado"))).stream().findFirst();
    }

    public Optional<String> cambioActivo(long empresaId, long productoId) {
        return jdbc.queryForList("""
                SELECT COALESCE(numero, 'en preparación') FROM inv_cambios_unidad
                WHERE empresa_id = :e AND producto_id = :p AND estado IN ('BLOQUEADO', 'APLICADO')
                """, Map.of("e", empresaId, "p", productoId), String.class).stream().findFirst();
    }

    public boolean aplicadoSinFinalizar(long empresaId, long productoId) {
        return jdbc.queryForObject("""
                SELECT COUNT(*) FROM inv_cambios_unidad
                WHERE empresa_id = :e AND producto_id = :p AND estado = 'APLICADO'
                """, Map.of("e", empresaId, "p", productoId), Long.class) > 0;
    }

    /** Reglas del producto contra la unidad que Catálogo no conoce y por tanto no reharía. */
    public List<String> reglasSinMigrar(long empresaId, long productoId, long unidadId) {
        return jdbc.queryForList("""
                SELECT o.codigo || ' a ' || d.codigo
                FROM inv_conversiones c
                JOIN inv_unidades o ON o.id = c.unidad_origen_id
                JOIN inv_unidades d ON d.id = c.unidad_destino_id
                WHERE c.empresa_id = :e AND c.producto_id = :p AND c.activo AND c.factor_conversion > 0
                  AND c.version_catalogo IS NULL AND :u IN (c.unidad_origen_id, c.unidad_destino_id)
                ORDER BY c.id
                """, Map.of("e", empresaId, "p", productoId, "u", unidadId), String.class);
    }

    public long siguienteConsecutivo(long empresaId) {
        jdbc.query("SELECT pg_advisory_xact_lock(hashtextextended(:clave, 0))",
                Map.of("clave", "inv-cu:" + empresaId), rs -> null);
        return jdbc.queryForObject("SELECT COALESCE(MAX(consecutivo), 0) + 1 FROM inv_cambios_unidad "
                + "WHERE empresa_id = :e", Map.of("e", empresaId), Long.class);
    }

    public void insertar(Nuevo n) {
        jdbc.update("""
                INSERT INTO inv_cambios_unidad (empresa_id, cambio_id, producto_id, unidad_anterior_id,
                    unidad_nueva_id, factor_numerador, factor_denominador, decimales, estado, huella, resultado,
                    creado_por, modificado_por)
                VALUES (:e, :c, :p, :ua, :un, :fn, :fd, :d, 'BLOQUEADO', :h, :r, :u, :u)
                """, new MapSqlParameterSource("e", n.empresaId()).addValue("c", n.cambioId())
                .addValue("p", n.productoId()).addValue("ua", n.unidadAnteriorId())
                .addValue("un", n.unidadNuevaId()).addValue("fn", n.factor().numerador())
                .addValue("fd", n.factor().denominador()).addValue("d", n.decimales())
                .addValue("h", n.huella())
                .addValue("r", n.resultado()).addValue("u", n.usuario(), Types.BIGINT));
    }

    public void numerar(long id, long consecutivo, String numero) {
        jdbc.update("UPDATE inv_cambios_unidad SET consecutivo = :c, numero = :n WHERE id = :id",
                Map.of("id", id, "c", consecutivo, "n", numero));
    }

    public void cambiarEstado(long id, EstadoCambioUnidad estado, String resultado, Long usuario) {
        jdbc.update("""
                UPDATE inv_cambios_unidad SET estado = :s, resultado = COALESCE(:r, resultado),
                    aplicado_en = CASE WHEN :s = 'APLICADO' THEN clock_timestamp() ELSE aplicado_en END,
                    modificado_en = now(), modificado_por = :u
                WHERE id = :id
                """, new MapSqlParameterSource("id", id).addValue("s", estado.name())
                .addValue("r", resultado, Types.VARCHAR).addValue("u", usuario, Types.BIGINT));
    }

    @Override
    public List<Paso> aplicados(long empresaId, long productoId) {
        return jdbc.query("""
                SELECT unidad_anterior_id, unidad_nueva_id, factor_numerador, factor_denominador
                FROM inv_cambios_unidad
                WHERE empresa_id = :e AND producto_id = :p AND estado IN ('APLICADO', 'FINALIZADO')
                ORDER BY aplicado_en, id
                """, Map.of("e", empresaId, "p", productoId), (rs, i) -> new Paso(rs.getLong(1), rs.getLong(2),
                new Equivalencia(rs.getBigDecimal(3), rs.getBigDecimal(4))));
    }

    /** Deja el saldo valorizado, ya en cero, escrito en la unidad nueva. */
    public void cambiarUnidadDelCosto(long empresaId, long productoId, long unidadId, BigDecimal ultimoCosto) {
        jdbc.update("""
                UPDATE inv_costos_producto SET unidad_id = :u, cantidad = 0, importe = 0, ultimo_costo = :c
                WHERE empresa_id = :e AND producto_id = :p
                """, Map.of("e", empresaId, "p", productoId, "u", unidadId, "c", ultimoCosto));
    }

    public record ReglaProducto(long id, long unidadOrigenId, long unidadDestinoId, BigDecimal factor,
                                String tipo) {}

    public List<ReglaProducto> reglasDelProducto(long empresaId, long productoId) {
        return jdbc.query("""
                SELECT id, unidad_origen_id, unidad_destino_id, factor_conversion, tipo_operacion
                FROM inv_conversiones WHERE empresa_id = :e AND producto_id = :p AND activo ORDER BY id
                """, Map.of("e", empresaId, "p", productoId), (rs, i) -> new ReglaProducto(rs.getLong(1),
                rs.getLong(2), rs.getLong(3), rs.getBigDecimal(4), rs.getString(5)));
    }

    public void desactivarRegla(long id) {
        jdbc.update("UPDATE inv_conversiones SET activo = false, modificado_en = now() WHERE id = :id",
                Map.of("id", id));
    }

    public void guardarRegla(long empresaId, long productoId, long origenId, long destinoId, BigDecimal factor,
                             String tipo) {
        jdbc.update("""
                INSERT INTO inv_conversiones (empresa_id, unidad_origen_id, unidad_destino_id, factor_conversion,
                    tipo_operacion, producto_id, activo)
                VALUES (:e, :o, :d, :f, :t, :p, true)
                ON CONFLICT (empresa_id, unidad_origen_id, unidad_destino_id, producto_id)
                DO UPDATE SET factor_conversion = :f, tipo_operacion = :t, activo = true, modificado_en = now()
                """, Map.of("e", empresaId, "p", productoId, "o", origenId, "d", destinoId, "f", factor, "t", tipo));
    }
}
