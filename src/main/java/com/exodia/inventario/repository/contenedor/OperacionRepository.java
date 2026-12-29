package com.exodia.inventario.repository.contenedor;

import com.exodia.inventario.domain.modelo.contenedor.Operacion;
import com.exodia.inventario.repository.projection.ContenedorStockProjection;
import com.exodia.inventario.repository.projection.ProductoBodegaStockProjection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

@Repository
public interface OperacionRepository extends JpaRepository<Operacion, Long>,
        JpaSpecificationExecutor<Operacion> {

    // ── Stock por contenedor (JPQL) ──────────────────────────────────────────────
    @Query("""
            SELECT COALESCE(SUM(o.cantidad), 0)
            FROM Operacion o
            WHERE o.contenedor.id = :contenedorId AND o.activo = true
            """)
    BigDecimal obtenerStockPorContenedor(@Param("contenedorId") Long contenedorId);

    // ── Stock por codigo de barras (JPQL) ────────────────────────────────────────
    @Query("""
            SELECT COALESCE(SUM(o.cantidad), 0)
            FROM Operacion o
            WHERE o.codigoBarras = :codigoBarras AND o.empresa.id = :empresaId AND o.activo = true
            """)
    BigDecimal obtenerStockPorBarcode(@Param("empresaId") Long empresaId,
                                      @Param("codigoBarras") String codigoBarras);

    // ── Stock agrupado por producto + bodega (native) ────────────────────────────
    @Query(value = """
            SELECT o.producto_id AS productoId, o.bodega_id AS bodegaId,
                   o.unidad_id AS unidadId, SUM(o.cantidad) AS stockCantidad
            FROM inv_operaciones o
            WHERE o.empresa_id = :empresaId AND o.activo = true
              AND (:bodegaId IS NULL OR o.bodega_id = :bodegaId)
              AND (:productoId IS NULL OR o.producto_id = :productoId)
            GROUP BY o.producto_id, o.bodega_id, o.unidad_id
            HAVING SUM(o.cantidad) <> 0
            """, nativeQuery = true)
    List<ProductoBodegaStockProjection> findStockPorProductoYBodega(
            @Param("empresaId") Long empresaId,
            @Param("bodegaId") Long bodegaId,
            @Param("productoId") Long productoId);

    @Override
    @EntityGraph(attributePaths = "tipoOperacion")
    Page<Operacion> findAll(Specification<Operacion> filtro, Pageable pageable);

    @Query("""
            SELECT o FROM Operacion o
            WHERE o.empresa.id = :empresaId AND o.activo = true
              AND o.productoId = :productoId
              AND (:todas = true OR o.bodega.id IN :bodegas)
              AND o.fechaOperacion >= COALESCE(:fechaDesde, o.fechaOperacion)
              AND o.fechaOperacion <= COALESCE(:fechaHasta, o.fechaOperacion)
            ORDER BY o.fechaOperacion ASC, o.id ASC
            """)
    List<Operacion> findAuxiliarInventario(
            @Param("empresaId") Long empresaId,
            @Param("productoId") Long productoId,
            @Param("todas") boolean todas,
            @Param("bodegas") java.util.Set<Long> bodegas,
            @Param("fechaDesde") OffsetDateTime fechaDesde,
            @Param("fechaHasta") OffsetDateTime fechaHasta);

    @Query("""
            SELECT COALESCE(SUM(o.cantidad), 0)
            FROM Operacion o
            WHERE o.empresa.id = :empresaId AND o.activo = true
              AND o.productoId = :productoId
              AND (:todas = true OR o.bodega.id IN :bodegas)
              AND o.fechaOperacion < :fechaDesde
            """)
    BigDecimal obtenerAcumuladoCantidadAntesDe(
            @Param("empresaId") Long empresaId,
            @Param("productoId") Long productoId,
            @Param("todas") boolean todas,
            @Param("bodegas") java.util.Set<Long> bodegas,
            @Param("fechaDesde") OffsetDateTime fechaDesde);

    @Query("""
            SELECT COALESCE(SUM(o.cantidad * o.precioUnitario), 0)
            FROM Operacion o
            WHERE o.empresa.id = :empresaId AND o.activo = true
              AND o.productoId = :productoId
              AND (:todas = true OR o.bodega.id IN :bodegas)
              AND o.fechaOperacion < :fechaDesde
            """)
    BigDecimal obtenerAcumuladoValorAntesDe(
            @Param("empresaId") Long empresaId,
            @Param("productoId") Long productoId,
            @Param("todas") boolean todas,
            @Param("bodegas") java.util.Set<Long> bodegas,
            @Param("fechaDesde") OffsetDateTime fechaDesde);

    /** Costo vigente del libro de costos; es por empresa, no por bodega. */
    @Query(value = """
            SELECT COALESCE((SELECT CASE WHEN cantidad > 0 THEN importe / cantidad ELSE ultimo_costo END
                             FROM inv_costos_producto
                             WHERE empresa_id = :empresaId AND producto_id = :productoId), 0)
            """, nativeQuery = true)
    BigDecimal obtenerCostoPromedioPonderado(@Param("empresaId") Long empresaId,
                                             @Param("productoId") Long productoId);

    // ── Contenedores disponibles FEFO (native) ───────────────────────────────────
    @Query(value = """
            SELECT
                c.id AS contenedorId, c.codigo_barras AS codigoBarras, c.sscc AS sscc,
                c.producto_id AS productoId, c.proveedor_id AS proveedorId,
                c.unidad_id AS unidadId, c.bodega_id AS bodegaId,
                c.ubicacion_id AS ubicacionId, c.precio_unitario AS precioUnitario,
                c.numero_lote AS numeroLote, c.fecha_vencimiento AS fechaVencimiento,
                ec.codigo AS estadoCodigo,
                COALESCE(SUM(o.cantidad), 0) AS stockCantidad,
                COALESCE((
                    SELECT SUM(r.cantidad_reservada - r.cantidad_cumplida)
                    FROM inv_reservas r
                    WHERE r.contenedor_id = c.id AND r.estado IN ('PENDIENTE','PARCIAL')
                ), 0) AS cantidadReservada
            FROM inv_contenedores c
            JOIN inv_estados_contenedor ec ON ec.id = c.estado_id
            JOIN inv_ubicaciones u ON u.id = c.ubicacion_id
            JOIN inv_bodegas b ON b.id = c.bodega_id
            LEFT JOIN inv_operaciones o ON o.contenedor_id = c.id AND o.activo = true
            WHERE c.empresa_id = :empresaId AND c.producto_id IN (:productoIds)
              AND c.bodega_id = :bodegaId AND ec.permite_picking = true AND c.activo = true
              AND (CAST(:unidadId AS BIGINT) IS NULL OR c.unidad_id = :unidadId)
              AND u.permite_picking = true AND u.tipo_ubicacion <> 'STANDBY'
              AND b.ubicacion_standby_id IS DISTINCT FROM u.id
            GROUP BY c.id, c.codigo_barras, c.producto_id, c.proveedor_id, c.unidad_id,
                     c.bodega_id, c.ubicacion_id, c.precio_unitario, c.numero_lote,
                     c.fecha_vencimiento, ec.codigo
            HAVING COALESCE(SUM(o.cantidad), 0)
                   - COALESCE((SELECT SUM(r.cantidad_reservada - r.cantidad_cumplida)
                               FROM inv_reservas r WHERE r.contenedor_id = c.id
                               AND r.estado IN ('PENDIENTE','PARCIAL')), 0) > 0
            -- cantidadDisponible = stockCantidad - cantidadReservada (calculada en ContenedorStockProjection)
            ORDER BY c.fecha_vencimiento ASC NULLS LAST, c.creado_en ASC
            """, nativeQuery = true)
    List<ContenedorStockProjection> findContenedoresDisponiblesFEFOPorProductos(
            @Param("empresaId") Long empresaId,
            @Param("productoIds") java.util.Collection<Long> productoIds,
            @Param("bodegaId") Long bodegaId,
            @Param("unidadId") Long unidadId);

    default List<ContenedorStockProjection> findContenedoresDisponiblesFEFO(Long empresaId, Long productoId,
                                                                            Long bodegaId, Long unidadId) {
        return findContenedoresDisponiblesFEFOPorProductos(empresaId, List.of(productoId), bodegaId, unidadId);
    }

    // ── Contenedores proximos a vencer (native) ──────────────────────────────────
    @Query(value = """
            SELECT
                c.id AS contenedorId, c.codigo_barras AS codigoBarras, c.sscc AS sscc,
                c.producto_id AS productoId, c.proveedor_id AS proveedorId,
                c.unidad_id AS unidadId, c.bodega_id AS bodegaId,
                c.ubicacion_id AS ubicacionId, c.precio_unitario AS precioUnitario,
                c.numero_lote AS numeroLote, c.fecha_vencimiento AS fechaVencimiento,
                ec.codigo AS estadoCodigo,
                COALESCE(SUM(o.cantidad), 0) AS stockCantidad,
                COALESCE((
                    SELECT SUM(r.cantidad_reservada - r.cantidad_cumplida)
                    FROM inv_reservas r
                    WHERE r.contenedor_id = c.id AND r.estado IN ('PENDIENTE','PARCIAL')
                ), 0) AS cantidadReservada
            FROM inv_contenedores c
            JOIN inv_estados_contenedor ec ON ec.id = c.estado_id
            LEFT JOIN inv_operaciones o ON o.contenedor_id = c.id AND o.activo = true
            WHERE c.empresa_id = :empresaId AND c.activo = true
              AND c.fecha_vencimiento IS NOT NULL
              AND c.fecha_vencimiento <= CURRENT_DATE + CAST(:diasAlerta AS INTEGER)
              AND (:bodegaId IS NULL OR c.bodega_id = :bodegaId)
            GROUP BY c.id, c.codigo_barras, c.producto_id, c.proveedor_id, c.unidad_id,
                     c.bodega_id, c.ubicacion_id, c.precio_unitario, c.numero_lote,
                     c.fecha_vencimiento, ec.codigo
            HAVING COALESCE(SUM(o.cantidad), 0) > 0
            ORDER BY c.fecha_vencimiento ASC
            """, nativeQuery = true)
    List<ContenedorStockProjection> findContenedoresProximosAVencer(
            @Param("empresaId") Long empresaId,
            @Param("bodegaId") Long bodegaId,
            @Param("diasAlerta") int diasAlerta);

    // ── Contenedores disponibles FIFO (native) ───────────────────────────────────
    @Query(value = """
            SELECT
                c.id AS contenedorId, c.codigo_barras AS codigoBarras, c.sscc AS sscc,
                c.producto_id AS productoId, c.proveedor_id AS proveedorId,
                c.unidad_id AS unidadId, c.bodega_id AS bodegaId,
                c.ubicacion_id AS ubicacionId, c.precio_unitario AS precioUnitario,
                c.numero_lote AS numeroLote, c.fecha_vencimiento AS fechaVencimiento,
                ec.codigo AS estadoCodigo,
                COALESCE(SUM(o.cantidad), 0) AS stockCantidad,
                COALESCE((
                    SELECT SUM(r.cantidad_reservada - r.cantidad_cumplida)
                    FROM inv_reservas r
                    WHERE r.contenedor_id = c.id AND r.estado IN ('PENDIENTE','PARCIAL')
                ), 0) AS cantidadReservada
            FROM inv_contenedores c
            JOIN inv_estados_contenedor ec ON ec.id = c.estado_id
            JOIN inv_ubicaciones u ON u.id = c.ubicacion_id
            JOIN inv_bodegas b ON b.id = c.bodega_id
            LEFT JOIN inv_operaciones o ON o.contenedor_id = c.id AND o.activo = true
            WHERE c.empresa_id = :empresaId AND c.producto_id = :productoId
              AND c.bodega_id = :bodegaId AND ec.permite_picking = true AND c.activo = true
              AND (CAST(:unidadId AS BIGINT) IS NULL OR c.unidad_id = :unidadId)
              AND u.permite_picking = true AND u.tipo_ubicacion <> 'STANDBY'
              AND b.ubicacion_standby_id IS DISTINCT FROM u.id
            GROUP BY c.id, c.codigo_barras, c.producto_id, c.proveedor_id, c.unidad_id,
                     c.bodega_id, c.ubicacion_id, c.precio_unitario, c.numero_lote,
                     c.fecha_vencimiento, ec.codigo
            HAVING COALESCE(SUM(o.cantidad), 0)
                   - COALESCE((SELECT SUM(r.cantidad_reservada - r.cantidad_cumplida)
                               FROM inv_reservas r WHERE r.contenedor_id = c.id
                               AND r.estado IN ('PENDIENTE','PARCIAL')), 0) > 0
            ORDER BY c.creado_en ASC
            """, nativeQuery = true)
    List<ContenedorStockProjection> findContenedoresDisponiblesFIFO(
            @Param("empresaId") Long empresaId,
            @Param("productoId") Long productoId,
            @Param("bodegaId") Long bodegaId,
            @Param("unidadId") Long unidadId);
}
