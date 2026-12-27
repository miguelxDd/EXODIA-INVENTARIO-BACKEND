package com.exodia.inventario.repository.catalogo;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class UsoCatalogoRepository {

    private static final String CON_SALDO = """
             AND c.activo AND (SELECT COALESCE(SUM(o.cantidad), 0) FROM inv_operaciones o
                               WHERE o.contenedor_id = c.id AND o.activo) > 0
            """;

    private static final String TRASLADO_ABIERTO = """
             AND t.activo AND et.codigo NOT IN ('RECIBIDO_COMPLETO', 'CANCELADO', 'CIERRE_FORZADO')
            """;

    private static final String TRASLADOS = """
            FROM inv_transferencias t JOIN inv_estados_transferencia et ON et.id = t.estado_id
            """;

    private final JdbcTemplate jdbc;

    public void bloquearBodega(Long id) {
        bloquear("inv_bodegas", id);
    }

    public void bloquearUbicacion(Long id) {
        bloquear("inv_ubicaciones", id);
    }

    public void bloquearUnidad(Long id) {
        bloquear("inv_unidades", id);
    }

    public void bloquearConversion(Long id) {
        bloquear("inv_conversiones", id);
    }

    public long contenedoresConSaldoEnBodega(Long empresaId, Long bodegaId) {
        return contar("SELECT COUNT(*) FROM inv_contenedores c WHERE c.empresa_id = ? AND c.bodega_id = ?" + CON_SALDO,
                empresaId, bodegaId);
    }

    public long reservasAbiertas(Long empresaId, Long bodegaId) {
        return contar("""
                SELECT COUNT(*) FROM inv_reservas
                WHERE empresa_id = ? AND bodega_id = ? AND estado IN ('PENDIENTE', 'PARCIAL')
                """, empresaId, bodegaId);
    }

    public long contenedoresConSaldoEnUbicacion(Long empresaId, Long ubicacionId) {
        return contar("SELECT COUNT(*) FROM inv_contenedores c WHERE c.empresa_id = ? AND c.ubicacion_id = ?" + CON_SALDO,
                empresaId, ubicacionId);
    }

    public long contenedoresConSaldoEnUnidad(Long empresaId, Long unidadId) {
        return contar("SELECT COUNT(*) FROM inv_contenedores c WHERE c.empresa_id = ? AND c.unidad_id = ?" + CON_SALDO,
                empresaId, unidadId);
    }

    public long contenedoresEnTransitoDesde(Long empresaId, Long ubicacionId) {
        return contar("SELECT COUNT(*) " + TRASLADOS + """
                JOIN inv_transferencia_contenedores tc ON tc.transferencia_id = t.id
                JOIN inv_contenedores c ON c.id = tc.contenedor_id
                WHERE t.empresa_id = ? AND c.ubicacion_id = ? AND tc.cantidad > COALESCE(tc.cantidad_recibida, 0)
                """ + TRASLADO_ABIERTO, empresaId, ubicacionId);
    }

    public long trasladosAbiertosDeBodega(Long empresaId, Long bodegaId) {
        return contar("SELECT COUNT(*) " + TRASLADOS
                + "WHERE t.empresa_id = ? AND (t.bodega_origen_id = ? OR t.bodega_destino_id = ?)" + TRASLADO_ABIERTO,
                empresaId, bodegaId, bodegaId);
    }

    public long trasladosAbiertosDeUnidad(Long empresaId, Long unidadId) {
        return contar("SELECT COUNT(DISTINCT t.id) " + TRASLADOS
                + "JOIN inv_transferencia_lineas l ON l.transferencia_id = t.id "
                + "WHERE t.empresa_id = ? AND l.unidad_id = ?" + TRASLADO_ABIERTO, empresaId, unidadId);
    }

    public long pickingsPendientes(Long empresaId, Long bodegaId) {
        return contar("""
                SELECT COUNT(*) FROM inv_ordenes_picking
                WHERE empresa_id = ? AND bodega_id = ? AND activo AND estado NOT IN ('COMPLETADO', 'CANCELADO')
                """, empresaId, bodegaId);
    }

    public long pickingsPendientesDeUnidad(Long empresaId, Long unidadId) {
        return contar("""
                SELECT COUNT(DISTINCT p.id) FROM inv_ordenes_picking p
                JOIN inv_picking_lineas l ON l.orden_picking_id = p.id
                WHERE p.empresa_id = ? AND l.unidad_id = ? AND p.activo AND p.estado NOT IN ('COMPLETADO', 'CANCELADO')
                """, empresaId, unidadId);
    }

    public long conteosEnProgreso(Long empresaId, Long bodegaId) {
        return contar("""
                SELECT COUNT(*) FROM inv_conteos_fisicos
                WHERE empresa_id = ? AND bodega_id = ? AND activo AND estado = 'EN_PROGRESO'
                """, empresaId, bodegaId);
    }

    public long bodegasConStandbyEn(Long empresaId, Long ubicacionId) {
        return contar("SELECT COUNT(*) FROM inv_bodegas WHERE empresa_id = ? AND ubicacion_standby_id = ? AND activo",
                empresaId, ubicacionId);
    }

    public long conversionesDeUnidad(Long empresaId, Long unidadId) {
        return contar("""
                SELECT COUNT(*) FROM inv_conversiones
                WHERE empresa_id = ? AND (unidad_origen_id = ? OR unidad_destino_id = ?) AND activo
                """, empresaId, unidadId, unidadId);
    }

    public long maximosMinimosDeUnidad(Long empresaId, Long unidadId) {
        return contar("SELECT COUNT(*) FROM inv_maximos_minimos WHERE empresa_id = ? AND unidad_id = ? AND activo",
                empresaId, unidadId);
    }

    public long contenedoresConvertidosConSaldo(Long empresaId, Long unidadOrigenId, Long unidadDestinoId,
                                                Long productoId) {
        return contar("""
                SELECT COUNT(DISTINCT c.id)
                FROM inv_operaciones e
                JOIN inv_tipos_operacion te ON te.id = e.tipo_operacion_id AND te.codigo = 'ENTRADA_CONVERSION'
                JOIN inv_contenedores c ON c.id = e.contenedor_id AND c.unidad_id = e.unidad_id
                JOIN inv_operaciones s ON s.contenedor_id = e.referencia_id AND s.unidad_id = ?
                JOIN inv_tipos_operacion ts ON ts.id = s.tipo_operacion_id AND ts.codigo = 'SALIDA_CONVERSION'
                WHERE e.empresa_id = ? AND e.unidad_id = ? AND (?::bigint IS NULL OR c.producto_id = ?)
                """ + CON_SALDO, unidadOrigenId, empresaId, unidadDestinoId, productoId, productoId);
    }

    private void bloquear(String tabla, Long id) {
        jdbc.queryForList("SELECT id FROM " + tabla + " WHERE id = ? FOR UPDATE", Long.class, id);
    }

    private long contar(String sql, Object... parametros) {
        return jdbc.queryForObject(sql, Long.class, parametros);
    }
}
