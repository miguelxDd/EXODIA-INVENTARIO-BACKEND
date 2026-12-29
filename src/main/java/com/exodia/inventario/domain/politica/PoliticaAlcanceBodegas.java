package com.exodia.inventario.domain.politica;

import java.util.Optional;
import java.util.Set;

/** Qué bodegas ve y opera quien hace la petición. Sin usuario no hay restricción. */
public interface PoliticaAlcanceBodegas {

    /** Vacío: todas. Ya intersecadas con la sucursal activa. */
    Optional<Set<Long>> bodegasPermitidas(long empresaId);

    /** Para lo que consolida toda la empresa; la sucursal activa no cuenta. */
    boolean abarcaTodaLaEmpresa();

    boolean permiteBodegaNueva(long empresaId, Long sucursalId);

    boolean permiteSucursal(long sucursalId);
}
