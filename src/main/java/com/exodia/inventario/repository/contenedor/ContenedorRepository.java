package com.exodia.inventario.repository.contenedor;

import java.util.List;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ContenedorRepository extends JpaRepository<Contenedor, Long>,
        JpaSpecificationExecutor<Contenedor> {

    Optional<Contenedor> findByEmpresaIdAndCodigoBarras(Long empresaId, String codigoBarras);

    Optional<Contenedor> findByEmpresaIdAndSscc(Long empresaId, String sscc);

    boolean existsByEmpresaIdAndCodigoBarras(Long empresaId, String codigoBarras);

    /** Sin cargar las entidades, para no dejarlas leídas antes de bloquearlas. */
    @Query("SELECT DISTINCT c.productoId FROM Contenedor c WHERE c.empresa.id = :empresaId AND c.id IN :ids")
    List<Long> productosDe(@Param("empresaId") Long empresaId, @Param("ids") List<Long> ids);

    List<Contenedor> findByEmpresaIdAndProductoIdOrderById(Long empresaId, Long productoId);

    @Query("SELECT c FROM Contenedor c WHERE c.empresa.id = :empresaId AND c.productoId = :productoId ORDER BY c.id")
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<Contenedor> bloquearDelProducto(@Param("empresaId") Long empresaId, @Param("productoId") Long productoId);

    @Query("SELECT c FROM Contenedor c WHERE c.id = :id AND c.empresa.id = :empresaId")
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Contenedor> findByIdForUpdate(@Param("empresaId") Long empresaId, @Param("id") Long id);

    @org.springframework.data.jpa.repository.Query(value = """
            SELECT COUNT(*) FROM inv_contenedores c
            WHERE c.ubicacion_id = :ubicacionId AND c.activo AND c.id <> :excluido
              AND (SELECT COALESCE(SUM(o.cantidad), 0) FROM inv_operaciones o
                   WHERE o.contenedor_id = c.id AND o.activo) > 0
            """, nativeQuery = true)
    long contarConStockEnUbicacion(@org.springframework.data.repository.query.Param("ubicacionId") Long ubicacionId,
                                   @org.springframework.data.repository.query.Param("excluido") Long excluido);

    @org.springframework.data.jpa.repository.Query(value = """
            SELECT COUNT(*) FROM inv_reservas r JOIN inv_contenedores c ON c.id = r.contenedor_id
            WHERE c.ubicacion_id = :ubicacionId AND r.estado IN ('PENDIENTE', 'PARCIAL')
            """, nativeQuery = true)
    long contarReservasVivasEnUbicacion(@org.springframework.data.repository.query.Param("ubicacionId") Long ubicacionId);
}
