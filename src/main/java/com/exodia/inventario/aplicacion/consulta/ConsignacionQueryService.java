package com.exodia.inventario.aplicacion.consulta;

import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.interfaz.dto.response.ConsumoConsignacionResponse;
import com.exodia.inventario.interfaz.dto.response.DevueltoConsignacionResponse;
import com.exodia.inventario.interfaz.mapper.ConsignacionMapper;
import com.exodia.inventario.repository.catalogo.BodegaRepository;
import com.exodia.inventario.repository.consignacion.ConsignacionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ConsignacionQueryService {

    private final BodegaRepository bodegas;
    private final ConsignacionRepository consignaciones;
    private final ConsignacionMapper mapper;

    @Transactional(readOnly = true)
    public List<ConsumoConsignacionResponse> pendientes(long empresaId, long bodegaId, LocalDate desde,
                                                        LocalDate hasta,
                                                        Long proveedorId) {
        exigirBodega(empresaId, bodegaId);
        return mapper.toResponseList(consignaciones.pendientes(empresaId, bodegaId, desde, hasta,
                proveedorId));
    }

    @Transactional(readOnly = true)
    public List<DevueltoConsignacionResponse> devueltos(long empresaId, long bodegaId, LocalDate desde,
                                                        LocalDate hasta, Long proveedorId) {
        exigirBodega(empresaId, bodegaId);
        return mapper.toDevueltos(consignaciones.devueltos(empresaId, bodegaId, desde, hasta, proveedorId));
    }

    private void exigirBodega(long empresaId, long bodegaId) {
        bodegas.findById(bodegaId).filter(b -> b.getEmpresa().getId() == empresaId)
                .orElseThrow(() -> new EntidadNoEncontradaException("Bodega", bodegaId));
    }
}
