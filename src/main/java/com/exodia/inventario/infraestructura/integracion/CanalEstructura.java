package com.exodia.inventario.infraestructura.integracion;

import com.exodia.inventario.domain.vo.Sucursal;

import java.util.List;
import java.util.Optional;

public interface CanalEstructura {

    List<Sucursal> sucursales(long empresaId);

    Optional<Sucursal> sucursal(long empresaId, long sucursalId);
}
