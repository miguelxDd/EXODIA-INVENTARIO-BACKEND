package com.exodia.inventario.repository.integracion;

import com.exodia.inventario.domain.modelo.integracion.EventoOutbox;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EventoOutboxRepository extends JpaRepository<EventoOutbox, Long> {

    @org.springframework.data.jpa.repository.Query(value = """
            SELECT * FROM inv_eventos_outbox
            WHERE activo AND estado IN ('PENDIENTE', 'FALLIDO') AND intentos < :maximo
                AND (intentos = 0 OR modificado_en <= now() - interval '30 seconds' * intentos)
            ORDER BY creado_en, id LIMIT 5 FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<EventoOutbox> reservarLote(@org.springframework.data.repository.query.Param("maximo") int maximo);
}
