package com.exodia.inventario.aplicacion.consulta;

import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.domain.vo.Sucursal;
import com.exodia.inventario.exception.EstructuraNoDisponibleException;
import com.exodia.inventario.infraestructura.integracion.EstructuraEmpresa;
import com.exodia.inventario.interfaz.dto.response.BodegaResponse;
import com.exodia.inventario.interfaz.dto.response.SucursalBodegaResponse;
import com.exodia.inventario.interfaz.mapper.BodegaMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** Filtra y presenta bodegas por sucursal; una bodega sin asignar es de la casa matriz. */
@Component
@RequiredArgsConstructor
public class SucursalDeBodega {

    private final EstructuraEmpresa estructura;
    private final BodegaMapper mapper;

    public List<Bodega> filtrar(Long empresaId, List<Bodega> bodegas, Long sucursalId) {
        if (sucursalId == null) return bodegas;
        boolean casaMatriz = estructura.vista(empresaId, Set.of(sucursalId)).casaMatriz()
                .orElseThrow(EstructuraNoDisponibleException::new).id().equals(sucursalId);
        return bodegas.stream().filter(b -> sucursalId.equals(b.getSucursalId())
                || casaMatriz && b.getSucursalId() == null).toList();
    }

    public BodegaResponse presentar(Long empresaId, Bodega bodega) {
        return presentar(empresaId, List.of(bodega)).getFirst();
    }

    public List<BodegaResponse> presentar(Long empresaId, List<Bodega> bodegas) {
        if (bodegas.isEmpty()) return List.of();
        var ids = bodegas.stream().map(Bodega::getSucursalId).filter(Objects::nonNull).collect(Collectors.toSet());
        var vista = estructura.vista(empresaId, ids);
        return bodegas.stream().map(b -> {
            Long asignada = b.getSucursalId();
            var sucursal = asignada == null ? vista.casaMatriz().orElse(null) : vista.sucursales().get(asignada);
            return mapper.toResponse(b).conSucursal(new SucursalBodegaResponse(
                    sucursal == null ? asignada : sucursal.id(),
                    sucursal == null ? null : sucursal.nombre(), asignada != null));
        }).toList();
    }
}
