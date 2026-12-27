package com.exodia.inventario.infraestructura.integracion;

import com.exodia.inventario.domain.vo.Sucursal;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

public interface EstructuraEmpresa {

    record Vista(Optional<Sucursal> casaMatriz, Map<Long, Sucursal> sucursales) {}

    /** Para lecturas: nunca falla; con el canal caído devuelve lo que haya proyectado. */
    Vista vista(long empresaId, Set<Long> sucursalIds);

    /** 503 si no se conoce. */
    Sucursal casaMatriz(long empresaId);

    /** Para escrituras: consulta el canal y, si está caído, acepta la proyección. */
    Sucursal exigirActiva(long empresaId, long sucursalId);
}
