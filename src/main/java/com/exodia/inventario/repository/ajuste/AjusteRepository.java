package com.exodia.inventario.repository.ajuste;

import com.exodia.inventario.domain.modelo.ajuste.Ajuste;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import jakarta.persistence.LockModeType;
import java.util.Optional;

@Repository
public interface AjusteRepository extends JpaRepository<Ajuste, Long>,
        org.springframework.data.jpa.repository.JpaSpecificationExecutor<Ajuste> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Ajuste a WHERE a.id = :id AND a.empresa.id = :empresaId")
    Optional<Ajuste> bloquear(@Param("empresaId") Long empresaId, @Param("id") Long id);
}
