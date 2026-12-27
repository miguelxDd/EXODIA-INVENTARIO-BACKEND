package com.exodia.inventario.repository.ajuste;

import com.exodia.inventario.domain.modelo.ajuste.MotivoAjuste;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MotivoAjusteRepository extends JpaRepository<MotivoAjuste, Long> {

    List<MotivoAjuste> findByEmpresaIdAndActivoTrueOrderByCodigo(Long empresaId);

    Optional<MotivoAjuste> findByIdAndEmpresaIdAndActivoTrue(Long id, Long empresaId);
}
