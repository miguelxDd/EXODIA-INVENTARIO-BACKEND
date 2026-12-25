package com.exodia.inventario.repository.conteo;

import com.exodia.inventario.domain.modelo.conteo.ConteoFisico;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface ConteoFisicoRepository extends JpaRepository<ConteoFisico, Long> {

    Page<ConteoFisico> findByEmpresaIdOrderByCreadoEnDesc(Long empresaId, Pageable pageable);

    Optional<ConteoFisico> findByEmpresaIdAndNumeroConteo(Long empresaId, String numeroConteo);
}
