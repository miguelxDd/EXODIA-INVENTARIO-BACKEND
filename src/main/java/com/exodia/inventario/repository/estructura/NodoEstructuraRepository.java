package com.exodia.inventario.repository.estructura;

import com.exodia.inventario.domain.enums.TipoNodo;
import com.exodia.inventario.domain.modelo.estructura.NodoEstructura;
import com.exodia.inventario.repository.projection.ResumenStockNodoProjection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface NodoEstructuraRepository extends JpaRepository<NodoEstructura, Long> {

    Optional<NodoEstructura> findByIdAndEmpresaId(Long id, Long empresaId);

    List<NodoEstructura> findByEmpresaIdAndBodegaId(Long empresaId, Long bodegaId);

    List<NodoEstructura> findByEmpresaIdAndBodegaIdAndActivoTrue(Long empresaId, Long bodegaId);

    Optional<NodoEstructura> findByEmpresaIdAndBodegaIdAndCodigo(Long empresaId, Long bodegaId, String codigo);

    Optional<NodoEstructura> findByEmpresaIdAndCodigoBarrasAndTipo(Long empresaId, String codigoBarras, TipoNodo tipo);

    List<NodoEstructura> findByEmpresaIdAndIdIn(Long empresaId, Collection<Long> ids);

    Optional<NodoEstructura> findByEmpresaIdAndCodigoBarras(Long empresaId, String codigoBarras);

    boolean existsByPadreIdAndActivoTrue(Long padreId);

    @Query(value = """
            SELECT COUNT(*) AS contenedores, COALESCE(SUM(t.stock), 0) AS cantidad
            FROM (
                SELECT SUM(o.cantidad) AS stock
                FROM inv_operaciones o
                JOIN inv_contenedores c ON c.id = o.contenedor_id
                JOIN inv_ubicaciones u ON u.id = c.ubicacion_id
                WHERE o.activo = true AND u.nodo_id IN (:nodoIds)
                GROUP BY c.id
                HAVING SUM(o.cantidad) > 0
            ) t
            """, nativeQuery = true)
    ResumenStockNodoProjection resumenStock(@Param("nodoIds") Collection<Long> nodoIds);
}
