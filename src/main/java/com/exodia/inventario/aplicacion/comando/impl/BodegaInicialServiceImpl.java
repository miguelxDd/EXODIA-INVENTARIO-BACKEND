package com.exodia.inventario.aplicacion.comando.impl;

import com.exodia.inventario.aplicacion.comando.BodegaInicialService;
import com.exodia.inventario.aplicacion.comando.BodegaService;
import com.exodia.inventario.interfaz.dto.request.AsegurarBodegaRequest;
import com.exodia.inventario.interfaz.dto.request.CrearBodegaRequest;
import com.exodia.inventario.interfaz.dto.response.BodegaAseguradaResponse;
import com.exodia.inventario.repository.catalogo.BodegaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class BodegaInicialServiceImpl implements BodegaInicialService {

    private final BodegaRepository bodegas;
    private final BodegaService servicio;

    @Override
    @Transactional
    public BodegaAseguradaResponse asegurar(Long empresaId, AsegurarBodegaRequest request) {
        var existente = bodegas.findByEmpresaIdAndCodigo(empresaId, request.codigo());
        if (existente.isPresent()) {
            return new BodegaAseguradaResponse(existente.get().getCodigo(), existente.get().getNombre(), false);
        }
        var creada = servicio.crear(empresaId, new CrearBodegaRequest(request.codigo(), request.nombre(), null, null,
                null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null,
                request.sucursalId()));
        return new BodegaAseguradaResponse(creada.codigo(), creada.nombre(), true);
    }
}
