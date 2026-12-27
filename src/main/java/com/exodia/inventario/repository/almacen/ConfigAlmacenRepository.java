package com.exodia.inventario.repository.almacen;

import com.exodia.inventario.domain.modelo.almacen.ConfigAlmacen;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ConfigAlmacenRepository extends JpaRepository<ConfigAlmacen, Long> {

    Optional<ConfigAlmacen> findByEmpresaId(Long empresaId);
}
