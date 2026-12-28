package com.exodia.inventario.repository.catalogo;

import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface UbicacionRepository extends JpaRepository<Ubicacion, Long>,
        org.springframework.data.jpa.repository.JpaSpecificationExecutor<Ubicacion> {

    boolean existsByBodegaIdAndCodigo(Long bodegaId, String codigo);

    boolean existsByBodegaEmpresaIdAndCodigoAndCodigoBarrasIsNullAndIdNot(Long empresaId, String codigo, Long id);

    List<Ubicacion> findByBodegaIdAndActivoTrue(Long bodegaId);

    List<Ubicacion> findByBodegaId(Long bodegaId);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM Ubicacion u WHERE u.id = :id")
    Optional<Ubicacion> findByIdForUpdate(@Param("id") Long id);

    Optional<Ubicacion> findByBodegaIdAndCodigo(Long bodegaId, String codigo);

    List<Ubicacion> findByBodegaEmpresaIdAndCodigoBarrasOrderById(Long empresaId, String codigoBarras);

    List<Ubicacion> findByBodegaEmpresaIdAndCodigoOrderById(Long empresaId, String codigo);

    long countByNodoIdInAndActivoTrue(Collection<Long> nodoIds);

    boolean existsByNodoIdAndActivoTrue(Long nodoId);

    List<Ubicacion> findByNodoIdInAndActivoTrueOrderByCodigo(Collection<Long> nodoIds);

    @Query("SELECT u.codigo FROM Ubicacion u WHERE u.bodega.id = :bodegaId")
    List<String> codigosDeBodega(@Param("bodegaId") Long bodegaId);

    @Query("SELECT u.nodo.id, COUNT(u) FROM Ubicacion u WHERE u.bodega.id = :bodegaId AND u.nodo IS NOT NULL AND u.activo = true GROUP BY u.nodo.id")
    List<Object[]> contarActivasPorNodo(@Param("bodegaId") Long bodegaId);
}
