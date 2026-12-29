package com.exodia.inventario.aplicacion.comando.impl;

import com.exodia.inventario.aplicacion.acceso.AlcanceBodegas;
import com.exodia.inventario.aplicacion.comando.AsignacionSucursal;
import com.exodia.inventario.aplicacion.comando.SucursalPendienteService;
import com.exodia.inventario.aplicacion.consulta.SucursalDeBodega;
import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.exception.SucursalYaAsignadaException;
import com.exodia.inventario.interfaz.dto.response.BodegaResponse;
import com.exodia.inventario.repository.catalogo.BodegaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

@Service
@RequiredArgsConstructor
public class SucursalPendienteServiceImpl implements SucursalPendienteService {

    private final BodegaRepository bodegas;
    private final AsignacionSucursal asignacion;
    private final SucursalDeBodega sucursales;
    private final AlcanceBodegas alcance;

    @Override
    @Transactional
    public BodegaResponse asignar(Long empresaId, Long bodegaId, Long sucursalId) {
        alcance.exigirTodaLaEmpresa();
        // Las inactivas también cuentan: mientras tengan nulo no se puede exigir la sucursal.
        Bodega bodega = bodegas.findByIdForUpdate(empresaId, bodegaId)
                .orElseThrow(() -> new EntidadNoEncontradaException("Bodega", bodegaId));
        if (bodega.getSucursalId() != null && !Objects.equals(bodega.getSucursalId(), sucursalId)) {
            throw new SucursalYaAsignadaException(bodega.getCodigo());
        }
        asignacion.cambiar(bodega, sucursalId);
        return sucursales.presentar(empresaId, bodega);
    }
}
