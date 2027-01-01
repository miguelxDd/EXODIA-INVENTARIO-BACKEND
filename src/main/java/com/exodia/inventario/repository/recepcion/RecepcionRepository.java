package com.exodia.inventario.repository.recepcion;

import com.exodia.inventario.domain.modelo.recepcion.Recepcion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface RecepcionRepository extends JpaRepository<Recepcion, Long>,
        org.springframework.data.jpa.repository.JpaSpecificationExecutor<Recepcion> {

    Optional<Recepcion> findByEmpresaIdAndNumeroRecepcion(Long empresaId, String numeroRecepcion);

    @org.springframework.data.jpa.repository.Query("""
            SELECT DISTINCT l.contenedor.id FROM RecepcionLinea l
            WHERE l.recepcion.empresa.id = :empresa AND l.recepcion.referenciaOrigenId = :orden
              AND l.recepcion.tipoRecepcion = com.exodia.inventario.domain.enums.TipoRecepcion.ORDEN_COMPRA
              AND l.productoId = :producto AND l.contenedor.estado.codigo = 'CUARENTENA'
            ORDER BY l.contenedor.id
            """)
    java.util.List<Long> enCuarentenaDeOrden(@org.springframework.data.repository.query.Param("empresa") Long empresaId,
            @org.springframework.data.repository.query.Param("orden") Long ordenId,
            @org.springframework.data.repository.query.Param("producto") Long productoId);
}
