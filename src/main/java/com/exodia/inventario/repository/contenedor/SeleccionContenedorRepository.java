package com.exodia.inventario.repository.contenedor;

import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SeleccionContenedorRepository extends org.springframework.data.repository.Repository<Contenedor, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Contenedor c WHERE c.lote.id = :loteId ORDER BY c.id")
    List<Contenedor> bloquearPorLote(@Param("loteId") Long loteId);

    @Query("""
            SELECT c.id FROM Contenedor c
            WHERE c.empresa.id = :empresaId AND c.activo = true AND c.lote.id = :loteId
              AND c.bodega.id = :bodegaId AND c.ubicacion.id <> :ubicacionId
              AND (SELECT COALESCE(SUM(o.cantidad), 0) FROM Operacion o
                   WHERE o.contenedor.id = c.id AND o.activo = true) > 0
            ORDER BY c.id
            """)
    List<Long> idsMoviblesDeLote(@Param("empresaId") Long empresaId, @Param("loteId") Long loteId,
                                 @Param("bodegaId") Long bodegaId, @Param("ubicacionId") Long ubicacionId);

    @Query("""
            SELECT DISTINCT c.id FROM RecepcionLinea l JOIN l.contenedor c
            WHERE l.recepcion.id = :recepcionId AND c.empresa.id = :empresaId AND c.activo = true
              AND c.bodega.id = :bodegaId AND c.ubicacion.id <> :ubicacionId
              AND (SELECT COALESCE(SUM(o.cantidad), 0) FROM Operacion o
                   WHERE o.contenedor.id = c.id AND o.activo = true) > 0
            ORDER BY c.id
            """)
    List<Long> idsMoviblesDeRecepcion(@Param("empresaId") Long empresaId, @Param("recepcionId") Long recepcionId,
                                      @Param("bodegaId") Long bodegaId, @Param("ubicacionId") Long ubicacionId);
}
