package com.exodia.inventario.aplicacion.consulta.impl;

import com.exodia.inventario.aplicacion.consulta.KardexQueryService;
import com.exodia.inventario.domain.modelo.contenedor.Operacion;
import com.exodia.inventario.repository.contenedor.EspecificacionKardex;
import com.exodia.inventario.repository.contenedor.OperacionRepository;
import com.exodia.inventario.repository.projection.FiltroKardex;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


/**
 * Implementacion del servicio de consultas de kardex.
 * Todas las operaciones son de solo lectura.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class KardexQueryServiceImpl implements KardexQueryService {

    private final com.exodia.inventario.aplicacion.acceso.AlcanceBodegas alcanceBodegas;
    private final OperacionRepository operacionRepository;

    @Override
    public Page<Operacion> consultarKardex(Long empresaId, FiltroKardex filtro, Long sucursalId, Pageable pageable) {
        var pedidas = filtro.bodegaIds() == null ? java.util.Set.<Long>of() : java.util.Set.copyOf(filtro.bodegaIds());
        var acotado = new FiltroKardex(filtro.contenedorId(), filtro.codigoBarras(), filtro.productoIds(),
                java.util.List.copyOf(alcanceBodegas.acotar(empresaId, pedidas, sucursalId)), filtro.ubicacionId(),
                filtro.proveedorId(), filtro.numeroLote(), filtro.tipos(), filtro.desde(), filtro.hasta());
        return operacionRepository.findAll(EspecificacionKardex.de(empresaId, acotado), pageable);
    }
}
