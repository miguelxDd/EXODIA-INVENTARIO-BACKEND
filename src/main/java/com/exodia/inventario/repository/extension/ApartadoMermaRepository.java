package com.exodia.inventario.repository.extension;

import com.exodia.inventario.domain.enums.TipoZona;
import com.exodia.inventario.domain.modelo.extension.ApartadoMerma;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ApartadoMermaRepository extends JpaRepository<ApartadoMerma, Long> {

    @Query("SELECT a FROM ApartadoMerma a WHERE a.contenedor.id = :contenedorId "
            + "AND a.cantidadBaja < a.cantidad AND a.contenedor.ubicacion.tipoZona = :zona ORDER BY a.id")
    List<ApartadoMerma> pendientesDe(@Param("contenedorId") Long contenedorId, @Param("zona") TipoZona zona);

    @Query("SELECT a FROM ApartadoMerma a WHERE a.empresa.id = :empresaId "
            + "AND a.cantidadBaja < a.cantidad AND a.contenedor.ubicacion.tipoZona = :zona "
            + "AND (:bodegaId IS NULL OR a.contenedor.bodega.id = :bodegaId) ORDER BY a.id")
    List<ApartadoMerma> pendientes(@Param("empresaId") Long empresaId, @Param("bodegaId") Long bodegaId,
                                   @Param("zona") TipoZona zona);
}
