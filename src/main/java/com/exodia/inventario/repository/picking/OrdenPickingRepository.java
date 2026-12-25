package com.exodia.inventario.repository.picking;

import com.exodia.inventario.domain.modelo.picking.OrdenPicking;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface OrdenPickingRepository extends JpaRepository<OrdenPicking, Long> {

    Page<OrdenPicking> findByEmpresaIdOrderByCreadoEnDesc(Long empresaId, Pageable pageable);

    Optional<OrdenPicking> findByEmpresaIdAndNumeroOrden(Long empresaId, String numeroOrden);
}
