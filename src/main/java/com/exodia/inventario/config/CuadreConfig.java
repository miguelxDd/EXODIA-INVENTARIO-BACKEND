package com.exodia.inventario.config;

import com.exodia.inventario.aplicacion.consulta.conciliacion.ReglaCuadre;
import com.exodia.inventario.aplicacion.consulta.conciliacion.ReglaCuadreSql;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

/** Invariantes de cuadre. Una regla nueva es un bean más. */
@Configuration
public class CuadreConfig {

    @Bean
    ReglaCuadre cuadreSaldoNegativo(NamedParameterJdbcTemplate jdbc) {
        return new ReglaCuadreSql("SALDO_NEGATIVO", 1, "Ningún contenedor tiene saldo negativo en el kardex", """
                SELECT 'CONTENEDOR' AS entidad, c.id AS entidad_id, '>= 0' AS esperado,
                       SUM(o.cantidad)::text AS encontrado, c.codigo_barras::text AS detalle
                FROM inv_contenedores c JOIN inv_operaciones o ON o.contenedor_id = c.id AND o.activo
                WHERE c.empresa_id = :empresaId
                GROUP BY c.id HAVING SUM(o.cantidad) < 0
                """, jdbc);
    }

    @Bean
    ReglaCuadre cuadreAgotadoConSaldo(NamedParameterJdbcTemplate jdbc) {
        return new ReglaCuadreSql("AGOTADO_CON_SALDO", 1, "Ningún contenedor marcado AGOTADO conserva saldo", """
                SELECT 'CONTENEDOR' AS entidad, c.id AS entidad_id, '0' AS esperado,
                       SUM(o.cantidad)::text AS encontrado, c.codigo_barras::text AS detalle
                FROM inv_contenedores c
                JOIN inv_estados_contenedor e ON e.id = c.estado_id AND e.codigo = 'AGOTADO'
                JOIN inv_operaciones o ON o.contenedor_id = c.id AND o.activo
                WHERE c.empresa_id = :empresaId
                GROUP BY c.id HAVING SUM(o.cantidad) <> 0
                """, jdbc);
    }

    @Bean
    ReglaCuadre cuadreMovimientoCoherente(NamedParameterJdbcTemplate jdbc) {
        return new ReglaCuadreSql("MOVIMIENTO_INCOHERENTE", 1,
                "Cada movimiento tiene el signo de su tipo y la empresa y producto de su contenedor", """
                SELECT 'OPERACION' AS entidad, o.id AS entidad_id, 'signo ' || t.signo AS esperado,
                       o.cantidad::text AS encontrado, 'contenedor ' || c.codigo_barras || ', tipo ' || t.codigo AS detalle
                FROM inv_operaciones o
                JOIN inv_tipos_operacion t ON t.id = o.tipo_operacion_id
                JOIN inv_contenedores c ON c.id = o.contenedor_id
                WHERE o.empresa_id = :empresaId AND o.activo
                  AND (sign(o.cantidad) <> t.signo OR c.empresa_id <> o.empresa_id OR c.producto_id <> o.producto_id)
                """, jdbc);
    }

    @Bean
    ReglaCuadre cuadreDocumentos(NamedParameterJdbcTemplate jdbc) {
        return new ReglaCuadreSql("DOCUMENTO_DISTINTO_DEL_KARDEX", 1,
                "Lo que dice cada documento coincide con su movimiento del kardex", """
                SELECT d.entidad, d.id AS entidad_id, d.cantidad::text AS esperado,
                       (CASE WHEN o.activo THEN d.factor * o.cantidad ELSE 0 END)::text AS encontrado,
                       'operación ' || o.id AS detalle
                FROM (
                    SELECT 'RECEPCION_LINEA' AS entidad, l.id, l.cantidad, 1 AS factor, l.operacion_id
                    FROM inv_recepcion_lineas l JOIN inv_recepciones r ON r.id = l.recepcion_id
                    WHERE r.empresa_id = :empresaId
                    UNION ALL
                    SELECT 'PICKING_ASIGNACION', a.id, a.cantidad_pickeada, -1, a.operacion_id
                    FROM inv_picking_linea_asignaciones a
                    JOIN inv_picking_lineas l ON l.id = a.picking_linea_id
                    JOIN inv_ordenes_picking p ON p.id = l.orden_picking_id
                    WHERE p.empresa_id = :empresaId
                    UNION ALL
                    SELECT 'AJUSTE_LINEA', l.id, l.cantidad_ajuste, 1, l.operacion_id
                    FROM inv_ajuste_lineas l JOIN inv_ajustes a ON a.id = l.ajuste_id
                    WHERE a.empresa_id = :empresaId
                ) d
                JOIN inv_operaciones o ON o.id = d.operacion_id
                WHERE d.cantidad <> CASE WHEN o.activo THEN d.factor * o.cantidad ELSE 0 END
                """, jdbc);
    }

    @Bean
    ReglaCuadre cuadreLoteContenedores(NamedParameterJdbcTemplate jdbc) {
        return new ReglaCuadreSql("LOTE_INCOHERENTE", 2,
                "El contenedor y su lote coinciden en empresa, producto, número y vencimiento", """
                SELECT 'CONTENEDOR' AS entidad, c.id AS entidad_id,
                       COALESCE(l.numero_lote || ' ' || COALESCE(l.fecha_vencimiento::text, ''), 'lote registrado') AS esperado,
                       c.numero_lote || ' ' || COALESCE(c.fecha_vencimiento::text, '') AS encontrado,
                       c.codigo_barras::text AS detalle
                FROM inv_contenedores c LEFT JOIN inv_lotes l ON l.id = c.lote_id
                WHERE c.empresa_id = :empresaId AND (
                    (c.lote_id IS NULL AND c.numero_lote IS NOT NULL AND btrim(c.numero_lote) <> '')
                    OR (c.lote_id IS NOT NULL AND (l.empresa_id <> c.empresa_id OR l.producto_id <> c.producto_id
                        OR l.numero_lote IS DISTINCT FROM c.numero_lote
                        OR l.fecha_vencimiento <> c.fecha_vencimiento)))
                """, jdbc);
    }

    @Bean
    ReglaCuadre cuadreLoteSaldo(NamedParameterJdbcTemplate jdbc) {
        return new ReglaCuadreSql("LOTE_SALDO", 2, "El saldo de cada lote es la suma de sus contenedores", """
                SELECT 'LOTE' AS entidad, l.id AS entidad_id, COALESCE(k.saldo, 0)::text AS esperado,
                       COALESCE(c.saldo, 0)::text AS encontrado, l.numero_lote::text AS detalle
                FROM inv_lotes l
                LEFT JOIN (SELECT producto_id, numero_lote, SUM(cantidad) AS saldo FROM inv_operaciones
                           WHERE empresa_id = :empresaId AND activo AND numero_lote IS NOT NULL
                           GROUP BY producto_id, numero_lote) k
                    ON k.producto_id = l.producto_id AND k.numero_lote = l.numero_lote
                LEFT JOIN (SELECT x.producto_id, x.numero_lote, SUM(o.cantidad) AS saldo
                           FROM inv_contenedores cn
                           JOIN inv_lotes x ON x.id = cn.lote_id
                           JOIN inv_operaciones o ON o.contenedor_id = cn.id AND o.activo
                           WHERE cn.empresa_id = :empresaId GROUP BY x.producto_id, x.numero_lote) c
                    ON c.producto_id = l.producto_id AND c.numero_lote = l.numero_lote
                WHERE l.empresa_id = :empresaId AND COALESCE(k.saldo, 0) <> COALESCE(c.saldo, 0)
                """, jdbc);
    }

    @Bean
    ReglaCuadre cuadreUbicacionKardex(NamedParameterJdbcTemplate jdbc) {
        return new ReglaCuadreSql("UBICACION_DISTINTA_DEL_KARDEX", 3,
                "El saldo de cada contenedor está en la ubicación donde figura", """
                SELECT 'CONTENEDOR' AS entidad, c.id AS entidad_id, '0 fuera de la ubicación ' || c.ubicacion_id AS esperado,
                       SUM(o.cantidad)::text AS encontrado, 'en la ubicación ' || o.ubicacion_id AS detalle
                FROM inv_contenedores c JOIN inv_operaciones o ON o.contenedor_id = c.id AND o.activo
                WHERE c.empresa_id = :empresaId AND (o.ubicacion_id <> c.ubicacion_id OR o.bodega_id <> c.bodega_id)
                GROUP BY c.id, o.ubicacion_id, o.bodega_id HAVING SUM(o.cantidad) <> 0
                """, jdbc);
    }

    @Bean
    ReglaCuadre cuadreUbicacionBodega(NamedParameterJdbcTemplate jdbc) {
        return new ReglaCuadreSql("UBICACION_DE_OTRA_BODEGA", 3,
                "Contenedor, ubicación y nodo pertenecen a la misma bodega", """
                SELECT 'CONTENEDOR' AS entidad, c.id AS entidad_id, 'bodega ' || c.bodega_id AS esperado,
                       'bodega ' || u.bodega_id AS encontrado, 'ubicación ' || u.codigo AS detalle
                FROM inv_contenedores c JOIN inv_ubicaciones u ON u.id = c.ubicacion_id
                WHERE c.empresa_id = :empresaId AND u.bodega_id <> c.bodega_id
                UNION ALL
                SELECT 'UBICACION', u.id, 'bodega ' || u.bodega_id, 'bodega ' || n.bodega_id, 'nodo ' || n.codigo
                FROM inv_ubicaciones u
                JOIN inv_bodegas b ON b.id = u.bodega_id
                JOIN inv_nodos_estructura n ON n.id = u.nodo_id
                WHERE b.empresa_id = :empresaId AND n.bodega_id <> u.bodega_id
                """, jdbc);
    }

    @Bean
    ReglaCuadre cuadreReservado(NamedParameterJdbcTemplate jdbc) {
        return new ReglaCuadreSql("RESERVADO_MAYOR_QUE_SALDO", 6, "Lo reservado no supera el saldo del contenedor", """
                SELECT 'CONTENEDOR' AS entidad, c.id AS entidad_id, '<= ' || COALESCE(k.saldo, 0) AS esperado,
                       r.reservado::text AS encontrado, c.codigo_barras::text AS detalle
                FROM inv_contenedores c
                JOIN (SELECT contenedor_id, SUM(cantidad_reservada - cantidad_cumplida) AS reservado
                      FROM inv_reservas WHERE empresa_id = :empresaId AND estado IN ('PENDIENTE', 'PARCIAL')
                      GROUP BY contenedor_id) r ON r.contenedor_id = c.id
                LEFT JOIN LATERAL (SELECT SUM(cantidad) AS saldo FROM inv_operaciones
                                   WHERE contenedor_id = c.id AND activo) k ON true
                WHERE c.empresa_id = :empresaId AND r.reservado > COALESCE(k.saldo, 0)
                """, jdbc);
    }

    @Bean
    ReglaCuadre cuadreReservaDespachada(NamedParameterJdbcTemplate jdbc) {
        return new ReglaCuadreSql("RESERVA_DE_VENTA_DESPACHADA", 6,
                "Una venta despachada no deja nada reservado", """
                SELECT 'RESERVA' AS entidad, r.id AS entidad_id, '0' AS esperado,
                       (r.cantidad_reservada - r.cantidad_cumplida)::text AS encontrado,
                       'venta ' || r.referencia_id AS detalle
                FROM inv_reservas r
                JOIN inv_salidas_venta s ON s.empresa_id = r.empresa_id AND s.venta_id = r.referencia_id
                WHERE r.empresa_id = :empresaId AND r.tipo_referencia = 'VENTA'
                  AND r.estado IN ('PENDIENTE', 'PARCIAL')
                """, jdbc);
    }
}
