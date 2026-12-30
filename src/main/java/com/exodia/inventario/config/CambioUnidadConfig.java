package com.exodia.inventario.config;

import com.exodia.inventario.domain.servicio.EquivalenciaHistorica;
import com.exodia.inventario.domain.servicio.EquivalenciaUnidad;
import com.exodia.inventario.domain.servicio.HistorialCambiosUnidad;
import com.exodia.inventario.domain.servicio.ReglaBloqueoCambio;
import com.exodia.inventario.domain.vo.BloqueoCambio;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.util.Map;

/** Bloqueos del cambio de unidad base que Inventario conoce. */
@Configuration
public class CambioUnidadConfig {

    @Bean
    EquivalenciaHistorica equivalenciaHistorica(HistorialCambiosUnidad historial, EquivalenciaUnidad equivalencias) {
        return new EquivalenciaHistorica(historial, equivalencias);
    }

    @Bean
    @Order(1)
    ReglaBloqueoCambio bloqueoPorReserva(NamedParameterJdbcTemplate jdbc) {
        return regla(jdbc, "RESERVA_ACTIVA", """
                SELECT COALESCE(p.numero_orden, t.numero_transferencia, r.codigo_barras),
                       'Reserva activa de ' || CASE r.tipo_referencia WHEN 'VENTA' THEN 'una venta'
                           WHEN 'PEDIDO_VENTA' THEN 'un pedido de venta'
                           WHEN 'TRANSFERENCIA' THEN 'un traslado' WHEN 'PICKING' THEN 'una orden de picking'
                           WHEN 'ORDEN_PRODUCCION' THEN 'una orden de producción' ELSE 'un documento' END
                       || ' sobre el contenedor ' || r.codigo_barras
                FROM inv_reservas r
                LEFT JOIN inv_ordenes_picking p ON r.tipo_referencia = 'PICKING' AND p.id = r.referencia_id
                    AND p.empresa_id = r.empresa_id
                LEFT JOIN inv_transferencias t ON r.tipo_referencia = 'TRANSFERENCIA' AND t.id = r.referencia_id
                    AND t.empresa_id = r.empresa_id
                WHERE r.empresa_id = :e AND r.producto_id = :p AND r.estado IN ('PENDIENTE', 'PARCIAL')
                ORDER BY r.id
                """);
    }

    @Bean
    @Order(2)
    ReglaBloqueoCambio bloqueoPorPicking(NamedParameterJdbcTemplate jdbc) {
        return regla(jdbc, "PICKING_ABIERTO", """
                SELECT o.numero_orden, 'La orden de picking ' || o.numero_orden || ' está ' || o.estado
                FROM inv_ordenes_picking o
                WHERE o.empresa_id = :e AND o.estado NOT IN ('COMPLETADO', 'CANCELADO', 'CERRADO')
                  AND EXISTS (SELECT 1 FROM inv_picking_lineas l
                              WHERE l.orden_picking_id = o.id AND l.producto_id = :p)
                ORDER BY o.id
                """);
    }

    @Bean
    @Order(3)
    ReglaBloqueoCambio bloqueoPorTraslado(NamedParameterJdbcTemplate jdbc) {
        return regla(jdbc, "TRASLADO_ABIERTO", """
                SELECT t.numero_transferencia, 'El traslado ' || t.numero_transferencia || ' está ' || s.nombre
                FROM inv_transferencias t JOIN inv_estados_transferencia s ON s.id = t.estado_id
                WHERE t.empresa_id = :e
                  AND s.codigo IN ('BORRADOR', 'CONFIRMADO', 'DESPACHADO', 'EN_TRANSITO', 'RECIBIDO_PARCIAL')
                  AND (EXISTS (SELECT 1 FROM inv_transferencia_lineas l
                               WHERE l.transferencia_id = t.id AND l.producto_id = :p)
                    OR EXISTS (SELECT 1 FROM inv_transferencia_contenedores x
                               JOIN inv_contenedores c ON c.id = x.contenedor_id
                               WHERE x.transferencia_id = t.id AND c.producto_id = :p))
                ORDER BY t.id
                """);
    }

    @Bean
    @Order(4)
    ReglaBloqueoCambio bloqueoPorConteo(NamedParameterJdbcTemplate jdbc) {
        return regla(jdbc, "CONTEO_EN_PROGRESO", """
                SELECT k.numero_conteo, 'El conteo ' || k.numero_conteo || ' en progreso tiene líneas del producto'
                FROM inv_conteos_fisicos k
                WHERE k.empresa_id = :e AND k.estado = 'EN_PROGRESO'
                  AND EXISTS (SELECT 1 FROM inv_conteo_lineas l JOIN inv_contenedores c ON c.id = l.contenedor_id
                              WHERE l.conteo_fisico_id = k.id AND c.producto_id = :p)
                ORDER BY k.id
                """);
    }

    @Bean
    @Order(5)
    ReglaBloqueoCambio bloqueoPorDocumento(NamedParameterJdbcTemplate jdbc) {
        return regla(jdbc, "DOCUMENTO_PENDIENTE", """
                SELECT r.numero_recepcion, 'La recepción ' || r.numero_recepcion || ' está sin aplicar'
                FROM inv_recepciones r
                WHERE r.empresa_id = :e AND r.estado NOT IN ('CONFIRMADO', 'CANCELADO', 'ANULADO')
                  AND EXISTS (SELECT 1 FROM inv_recepcion_lineas l
                              WHERE l.recepcion_id = r.id AND l.producto_id = :p)
                UNION ALL
                SELECT a.numero_ajuste, 'El ajuste ' || a.numero_ajuste || ' está sin aplicar'
                FROM inv_ajustes a
                WHERE a.empresa_id = :e AND a.estado NOT IN ('APLICADO', 'RECHAZADO')
                  AND EXISTS (SELECT 1 FROM inv_ajuste_lineas l JOIN inv_contenedores c ON c.id = l.contenedor_id
                              WHERE l.ajuste_id = a.id AND c.producto_id = :p)
                """);
    }

    private static ReglaBloqueoCambio regla(NamedParameterJdbcTemplate jdbc, String codigo, String sql) {
        return (empresaId, productoId) -> jdbc.query(sql, Map.of("e", empresaId, "p", productoId),
                (rs, i) -> new BloqueoCambio(codigo, rs.getString(1), rs.getString(2)));
    }
}
