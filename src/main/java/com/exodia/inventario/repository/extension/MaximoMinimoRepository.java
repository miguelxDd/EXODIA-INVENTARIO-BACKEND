package com.exodia.inventario.repository.extension;

import com.exodia.inventario.domain.modelo.extension.MaximoMinimo;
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

    @Query(value = "SELECT CAST(pg_advisory_xact_lock(hashtextextended(:clave, 2)) AS text)", nativeQuery = true)
    String bloquearRecalculo(@Param("clave") String clave);

    @Modifying
    @Query("UPDATE MaximoMinimo m SET m.stockActualCalculado = :saldo, m.ultimaVerificacion = :ahora WHERE m.id = :id")
    void guardarVerificacion(@Param("id") Long id, @Param("saldo") BigDecimal saldo,
                             @Param("ahora") OffsetDateTime ahora);

    @Query("SELECT DISTINCT m.empresa.id FROM MaximoMinimo m WHERE m.activo = true ORDER BY m.empresa.id")
    List<Long> empresasConReglas();
}
