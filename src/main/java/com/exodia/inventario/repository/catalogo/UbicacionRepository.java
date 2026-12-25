package com.exodia.inventario.repository.catalogo;

import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UbicacionRepository extends JpaRepository<Ubicacion, Long> {

    List<Ubicacion> findByBodegaIdAndActivoTrue(Long bodegaId);

    Optional<Ubicacion> findByBodegaIdAndCodigo(Long bodegaId, String codigo);

    List<Ubicacion> findByBodegaEmpresaIdAndCodigoBarrasOrderById(Long empresaId, String codigoBarras);

    List<Ubicacion> findByBodegaEmpresaIdAndCodigoOrderById(Long empresaId, String codigo);
}
