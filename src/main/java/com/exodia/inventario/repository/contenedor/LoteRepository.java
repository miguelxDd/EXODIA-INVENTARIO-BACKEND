package com.exodia.inventario.repository.contenedor;

import com.exodia.inventario.domain.enums.EstadoLote;
import com.exodia.inventario.domain.modelo.contenedor.Lote;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface LoteRepository extends JpaRepository<Lote, Long>,
        org.springframework.data.jpa.repository.JpaSpecificationExecutor<Lote> {

    Optional<Lote> findByIdAndEmpresaId(Long id, Long empresaId);

    @Query(value = "SELECT CAST(pg_advisory_xact_lock(hashtextextended(:clave, 0)) AS text)", nativeQuery = true)
    String bloquearNumero(@Param("clave") String clave);

    Optional<Lote> findByEmpresaIdAndNumeroLoteAndProductoId(Long empresaId, String numeroLote,
                                                              Long productoId);

    List<Lote> findAllByEmpresaIdAndNumeroLoteAndProductoId(Long empresaId, String numeroLote, Long productoId);

    List<Lote> findByEmpresaIdAndProductoId(Long empresaId, Long productoId);

    List<Lote> findByEmpresaId(Long empresaId);

    @Query("""
            SELECT l FROM Lote l
            WHERE l.empresa.id = :empresaId
              AND l.fechaVencimiento IS NOT NULL
              AND l.fechaVencimiento <= :fechaLimite
              AND l.estado NOT IN :estadosExcluidos
            ORDER BY l.fechaVencimiento ASC
            """)
    List<Lote> findPorVencer(@Param("empresaId") Long empresaId,
                             @Param("fechaLimite") LocalDate fechaLimite,
                             @Param("estadosExcluidos") List<EstadoLote> estadosExcluidos);
}
