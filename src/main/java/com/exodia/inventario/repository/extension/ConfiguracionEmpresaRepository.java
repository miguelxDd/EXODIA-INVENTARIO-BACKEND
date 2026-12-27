package com.exodia.inventario.repository.extension;

import com.exodia.inventario.domain.modelo.extension.ConfiguracionEmpresa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ConfiguracionEmpresaRepository extends JpaRepository<ConfiguracionEmpresa, Long> {

    Optional<ConfiguracionEmpresa> findByEmpresaId(Long empresaId);

    @Query(value = "SELECT CAST(pg_advisory_xact_lock(hashtextextended(:clave, 3)) AS text)", nativeQuery = true)
    String bloquearAlta(@Param("clave") String clave);
}
