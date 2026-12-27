package com.exodia.inventario.repository.picking;

import com.exodia.inventario.domain.modelo.picking.OrdenPicking;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface OrdenPickingRepository extends JpaRepository<OrdenPicking, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM OrdenPicking o WHERE o.id = :id")
    Optional<OrdenPicking> findByIdForUpdate(@Param("id") Long id);

    Page<OrdenPicking> findByEmpresaIdOrderByCreadoEnDesc(Long empresaId, Pageable pageable);

    Optional<OrdenPicking> findByEmpresaIdAndNumeroOrden(Long empresaId, String numeroOrden);
}
