package com.exodia.inventario.repository.almacen;

import com.exodia.inventario.domain.modelo.almacen.BodegaDefectos;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface BodegaDefectosRepository extends JpaRepository<BodegaDefectos, Long> {

    Optional<BodegaDefectos> findByBodegaId(Long bodegaId);
}
