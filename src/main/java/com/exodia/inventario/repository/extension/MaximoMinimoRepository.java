package com.exodia.inventario.repository.extension;

import com.exodia.inventario.domain.modelo.extension.MaximoMinimo;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MaximoMinimoRepository extends JpaRepository<MaximoMinimo, Long> {

    Optional<MaximoMinimo> findByEmpresaIdAndProductoIdAndBodegaId(Long empresaId,
                                                                    Long productoId,
                                                                    Long bodegaId);

    List<MaximoMinimo> findByEmpresaIdAndProductoId(Long empresaId, Long productoId);

    @Query("""
            SELECT m FROM MaximoMinimo m
            WHERE m.empresa.id = :empresaId AND m.activo = true
              AND (:bodegaId IS NULL OR m.bodega.id = :bodegaId)
              AND (:productoId IS NULL OR m.productoId = :productoId)
            ORDER BY m.bodega.id, m.productoId
            """)
    List<MaximoMinimo> buscar(@Param("empresaId") Long empresaId, @Param("bodegaId") Long bodegaId,
                              @Param("productoId") Long productoId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT m FROM MaximoMinimo m
            WHERE m.empresa.id = :empresaId AND m.activo = true
              AND (:bodegaId IS NULL OR m.bodega.id = :bodegaId)
              AND (:productoId IS NULL OR m.productoId = :productoId)
            ORDER BY m.bodega.id, m.productoId
            """)
    List<MaximoMinimo> bloquear(@Param("empresaId") Long empresaId, @Param("bodegaId") Long bodegaId,
                                @Param("productoId") Long productoId);

    @Modifying
    @Query(value = "UPDATE inv_maximos_minimos SET bajo_minimo_avisado = true WHERE id = :id AND NOT bajo_minimo_avisado",
            nativeQuery = true)
    int marcarAvisado(@Param("id") Long id);

    @Modifying
    @Query(value = "UPDATE inv_maximos_minimos SET bajo_minimo_avisado = false WHERE id = :id AND bajo_minimo_avisado",
            nativeQuery = true)
    void rearmarAviso(@Param("id") Long id);

    @Modifying
    @Query("UPDATE MaximoMinimo m SET m.stockActualCalculado = :saldo, m.ultimaVerificacion = :ahora WHERE m.id = :id")
    void guardarVerificacion(@Param("id") Long id, @Param("saldo") BigDecimal saldo,
                             @Param("ahora") OffsetDateTime ahora);

    @Query("SELECT DISTINCT m.empresa.id FROM MaximoMinimo m WHERE m.activo = true AND m.empresa.activo = true ORDER BY m.empresa.id")
    List<Long> empresasConReglas();
}
