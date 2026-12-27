package com.exodia.inventario.repository.catalogo;

import com.exodia.inventario.domain.enums.TipoEtiquetado;
import com.exodia.inventario.domain.modelo.estructura.EtiquetaReemplazada;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EtiquetaReemplazadaRepository extends JpaRepository<EtiquetaReemplazada, Long> {

    Optional<EtiquetaReemplazada> findFirstByEmpresaIdAndCodigoAnteriorOrderByIdDesc(Long empresaId, String codigo);

    List<EtiquetaReemplazada> findByEmpresaIdAndTipoAndReferenciaIdOrderByIdDesc(Long empresaId, TipoEtiquetado tipo,
                                                                                 Long referenciaId);
}
