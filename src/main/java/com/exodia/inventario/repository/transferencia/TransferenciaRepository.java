package com.exodia.inventario.repository.transferencia;

import com.exodia.inventario.domain.modelo.transferencia.Transferencia;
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
public interface TransferenciaRepository extends JpaRepository<Transferencia, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM Transferencia t WHERE t.id = :id AND t.empresa.id = :empresaId")
    Optional<Transferencia> bloquear(@Param("empresaId") Long empresaId, @Param("id") Long id);

    @Query("""
            SELECT COUNT(tc) FROM TransferenciaContenedor tc
            WHERE tc.contenedor.id = :contenedorId AND tc.transferencia.id <> :transferenciaId
              AND tc.cantidad > tc.cantidadRecibida
              AND tc.transferencia.estadoTransferencia.codigo IN ('DESPACHADO', 'EN_TRANSITO', 'RECIBIDO_PARCIAL')
            """)
    long contarOtrosTransitos(@Param("contenedorId") Long contenedorId,
                              @Param("transferenciaId") Long transferenciaId);

    Page<Transferencia> findByEmpresaIdOrderByCreadoEnDesc(Long empresaId, Pageable pageable);

    Optional<Transferencia> findByEmpresaIdAndNumeroTransferencia(Long empresaId, String numeroTransferencia);
}
