package com.exodia.inventario.repository.catalogo;

import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BodegaRepository extends JpaRepository<Bodega, Long> {

    List<Bodega> findByEmpresaIdAndActivoTrue(Long empresaId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Bodega b where b.id = :id and b.empresa.id = :empresaId")
    Optional<Bodega> findByIdForUpdate(@Param("empresaId") Long empresaId, @Param("id") Long id);

    List<Bodega> findByEmpresaIdAndSucursalIdIsNullOrderByCodigo(Long empresaId);

    Optional<Bodega> findByEmpresaIdAndCodigo(Long empresaId, String codigo);
}
