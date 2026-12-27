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

    @Query("SELECT c FROM Contenedor c WHERE c.id = :id")
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Contenedor> findByIdForUpdate(@Param("id") Long id);
}
