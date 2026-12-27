package com.exodia.inventario.repository.recepcion;

import com.exodia.inventario.domain.modelo.recepcion.Recepcion;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface RecepcionRepository extends JpaRepository<Recepcion, Long>,
        org.springframework.data.jpa.repository.JpaSpecificationExecutor<Recepcion> {

    Optional<Recepcion> findByEmpresaIdAndNumeroRecepcion(Long empresaId, String numeroRecepcion);
}
