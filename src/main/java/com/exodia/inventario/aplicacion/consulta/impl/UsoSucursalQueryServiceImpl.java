package com.exodia.inventario.aplicacion.consulta.impl;

import com.exodia.inventario.aplicacion.consulta.UsoSucursalQueryService;
import com.exodia.inventario.interfaz.dto.response.UsoSucursalResponse;
import com.exodia.inventario.repository.catalogo.BodegaRepository;
import com.exodia.inventario.repository.integracion.SucursalProyeccionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;

@Service
@RequiredArgsConstructor
public class UsoSucursalQueryServiceImpl implements UsoSucursalQueryService {

    private final BodegaRepository bodegas;
    private final SucursalProyeccionRepository proyeccion;

    // Solo la proyección: quien pregunta es Configuración y no se le devuelve la llamada.
    @Override
    @Transactional(readOnly = true)
    public UsoSucursalResponse consultar(Long empresaId, Long sucursalId) {
        boolean casaMatriz = proyeccion.listar(empresaId, Duration.ZERO).stream()
                .anyMatch(f -> f.sucursal().esCasaMatriz() && f.sucursal().id().equals(sucursalId));
        return new UsoSucursalResponse(bodegas.findByEmpresaIdAndActivoTrue(empresaId).stream()
                .filter(b -> sucursalId.equals(b.getSucursalId()) || casaMatriz && b.getSucursalId() == null)
                .map(b -> new UsoSucursalResponse.BodegaEnUso(b.getCodigo(), b.getNombre()))
                .toList());
    }
}
