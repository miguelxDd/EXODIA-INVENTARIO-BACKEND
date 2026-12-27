package com.exodia.inventario.infraestructura.integracion;

import com.exodia.inventario.domain.vo.Sucursal;

import java.util.List;
import java.util.Optional;

/** Canal interno de Configuración. Lanza una excepción si no se puede saber la respuesta. */
public interface CanalEstructura {

    List<Sucursal> sucursales(long empresaId);

    /** Vacío si la empresa no tiene esa sucursal. */
    Optional<Sucursal> sucursal(long empresaId, long sucursalId);
}
