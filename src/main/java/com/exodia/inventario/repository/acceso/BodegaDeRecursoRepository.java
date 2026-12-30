package com.exodia.inventario.repository.acceso;

import com.exodia.inventario.domain.enums.RecursoBodega;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Bodegas de cada recurso, siempre dentro de la empresa: lo ajeno no devuelve nada y sigue siendo un 404 normal. */
@Repository
@RequiredArgsConstructor
public class BodegaDeRecursoRepository {

    public record BodegaEmpresa(long id, Long sucursalId) {}

    private final NamedParameterJdbcTemplate jdbc;

    public List<BodegaEmpresa> bodegas(long empresaId) {
        return jdbc.query("SELECT id, sucursal_id FROM inv_bodegas WHERE empresa_id = :e",
                Map.of("e", empresaId),
                (rs, i) -> new BodegaEmpresa(rs.getLong("id"), rs.getObject("sucursal_id", Long.class)));
    }

    /** Por cada referencia encontrada, sus bodegas. */
    public Map<String, List<Long>> de(long empresaId, RecursoBodega recurso, Collection<?> referencias) {
        var parametros = new MapSqlParameterSource("e", empresaId).addValue("ids", referencias);
        return jdbc.query(sql(recurso), parametros,
                        (rs, i) -> Map.entry(rs.getString(1), rs.getLong(2)))
                .stream()
                .collect(Collectors.groupingBy(Map.Entry::getKey,
                        Collectors.mapping(Map.Entry::getValue, Collectors.toList())));
    }

    private static String sql(RecursoBodega recurso) {
        return switch (recurso) {
            case BODEGA -> "SELECT id, id FROM inv_bodegas WHERE empresa_id = :e AND id IN (:ids)";
            case UBICACION -> """
                    SELECT u.id, u.bodega_id FROM inv_ubicaciones u JOIN inv_bodegas b ON b.id = u.bodega_id
                    WHERE b.empresa_id = :e AND u.id IN (:ids)""";
            case NODO -> propia("inv_nodos_estructura");
            case CONTENEDOR -> propia("inv_contenedores");
            case CONTENEDOR_CODIGO -> """
                    SELECT codigo_barras, bodega_id FROM inv_contenedores
                    WHERE empresa_id = :e AND codigo_barras IN (:ids)
                    UNION
                    SELECT sscc, bodega_id FROM inv_contenedores WHERE empresa_id = :e AND sscc IN (:ids)""";
            case RECEPCION -> propia("inv_recepciones");
            case AJUSTE -> propia("inv_ajustes");
            case PICKING -> propia("inv_ordenes_picking");
            case CONTEO -> propia("inv_conteos_fisicos");
            case RESERVA -> propia("inv_reservas");
            case MERMA -> """
                    SELECT m.id, COALESCE(o.bodega_id, c.bodega_id) FROM inv_registros_merma m
                    JOIN inv_contenedores c ON c.id = m.contenedor_id
                    LEFT JOIN inv_operaciones o ON o.id = m.operacion_id
                    WHERE m.empresa_id = :e AND m.id IN (:ids)""";
            case MAXIMO_MINIMO -> propia("inv_maximos_minimos");
            case CONFIG_MERMA -> propia("inv_config_merma") + " AND bodega_id IS NOT NULL";
            case TRANSFERENCIA -> """
                    SELECT id, bodega_origen_id FROM inv_transferencias WHERE empresa_id = :e AND id IN (:ids)
                    UNION
                    SELECT id, bodega_destino_id FROM inv_transferencias WHERE empresa_id = :e AND id IN (:ids)""";
            case TRANSFERENCIA_ORIGEN ->
                    "SELECT id, bodega_origen_id FROM inv_transferencias WHERE empresa_id = :e AND id IN (:ids)";
            case TRANSFERENCIA_DESTINO ->
                    "SELECT id, bodega_destino_id FROM inv_transferencias WHERE empresa_id = :e AND id IN (:ids)";
            case LOTE, LOTE_COMPLETO -> """
                    SELECT DISTINCT lote_id, bodega_id FROM inv_contenedores
                    WHERE empresa_id = :e AND lote_id IN (:ids)""";
            case SALIDA_VENTA -> """
                    SELECT s.venta_id, p.bodega_id FROM inv_salidas_venta s
                    JOIN inv_ordenes_picking p ON s.origen = 'inv_ordenes_picking' AND p.id = s.origen_id
                    WHERE s.empresa_id = :e AND s.venta_id IN (:ids)
                    UNION
                    SELECT s.venta_id, a.bodega_id FROM inv_salidas_venta s
                    JOIN inv_ajustes a ON s.origen = 'inv_ajustes' AND a.id = s.origen_id
                    WHERE s.empresa_id = :e AND s.venta_id IN (:ids)""";
            case RESERVAS_VENTA -> """
                    SELECT DISTINCT referencia_id, bodega_id FROM inv_reservas
                    WHERE empresa_id = :e AND tipo_referencia = 'VENTA' AND referencia_id IN (:ids)""";
            case RESERVAS_PEDIDO -> """
                    SELECT DISTINCT referencia_id, bodega_id FROM inv_reservas
                    WHERE empresa_id = :e AND tipo_referencia = 'PEDIDO_VENTA' AND referencia_id IN (:ids)""";
        };
    }

    private static String propia(String tabla) {
        return "SELECT id, bodega_id FROM " + tabla + " WHERE empresa_id = :e AND id IN (:ids)";
    }
}
