package com.exodia.inventario.aplicacion.consulta.impl;

import com.exodia.inventario.aplicacion.consulta.EstructuraQueryService;
import com.exodia.inventario.domain.modelo.estructura.NodoEstructura;
import com.exodia.inventario.domain.servicio.ArbolEstructura;
import com.exodia.inventario.domain.servicio.RutaEstructura;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.interfaz.dto.response.NodoArbolResponse;
import com.exodia.inventario.interfaz.dto.response.NodoDetalleResponse;
import com.exodia.inventario.interfaz.dto.response.NodoResponse;
import com.exodia.inventario.interfaz.dto.response.UbicacionResponse;
import com.exodia.inventario.interfaz.mapper.NodoEstructuraMapper;
import com.exodia.inventario.interfaz.mapper.UbicacionMapper;
import com.exodia.inventario.repository.catalogo.BodegaRepository;
import com.exodia.inventario.repository.catalogo.UbicacionRepository;
import com.exodia.inventario.repository.estructura.NodoEstructuraRepository;
import com.exodia.inventario.repository.projection.ResumenStockNodoProjection;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EstructuraQueryServiceImpl implements EstructuraQueryService {

    private final NodoEstructuraRepository nodoRepository;
    private final BodegaRepository bodegaRepository;
    private final UbicacionRepository ubicacionRepository;
    private final NodoEstructuraMapper nodoMapper;
    private final UbicacionMapper ubicacionMapper;

    @Override
    public List<NodoArbolResponse> arbol(Long empresaId, Long bodegaId, boolean incluirInactivos) {
        bodegaRepository.findById(bodegaId)
                .filter(b -> b.getEmpresa().getId().equals(empresaId))
                .orElseThrow(() -> new EntidadNoEncontradaException("Bodega", bodegaId));
        List<NodoEstructura> nodos = incluirInactivos
                ? nodoRepository.findByEmpresaIdAndBodegaId(empresaId, bodegaId)
                : nodoRepository.findByEmpresaIdAndBodegaIdAndActivoTrue(empresaId, bodegaId);
        Map<Long, Long> ubicaciones = new HashMap<>();
        ubicacionRepository.contarActivasPorNodo(bodegaId)
                .forEach(f -> ubicaciones.put((Long) f[0], (Long) f[1]));
        ArbolEstructura arbol = new ArbolEstructura(nodos);
        return arbol.raices().stream().map(n -> rama(arbol, n, ubicaciones)).toList();
    }

    @Override
    public NodoDetalleResponse detalle(Long empresaId, Long nodoId) {
        NodoEstructura nodo = nodoRepository.findByIdAndEmpresaId(nodoId, empresaId)
                .orElseThrow(() -> new EntidadNoEncontradaException("Nodo de estructura", nodoId));
        ArbolEstructura arbol = arbolDeBodega(empresaId, nodo);
        Set<Long> ids = arbol.subarbol(nodoId);
        ResumenStockNodoProjection stock = nodoRepository.resumenStock(ids);
        var resumen = new NodoDetalleResponse.Resumen(ids.size() - 1L,
                ubicacionRepository.countByNodoIdInAndActivoTrue(ids), stock.getContenedores(), stock.getCantidad());
        List<NodoResponse> cadena = RutaEstructura.cadena(nodo).stream().map(nodoMapper::toResponse).toList();
        return new NodoDetalleResponse(nodoMapper.toResponse(nodo), RutaEstructura.legible(nodo), cadena,
                arbol.hijos(nodoId).stream().map(nodoMapper::toResponse).toList(), resumen);
    }

    @Override
    public List<UbicacionResponse> ubicaciones(Long empresaId, Long nodoId, boolean incluirDescendientes) {
        NodoEstructura nodo = nodoRepository.findByIdAndEmpresaId(nodoId, empresaId)
                .orElseThrow(() -> new EntidadNoEncontradaException("Nodo de estructura", nodoId));
        Set<Long> ids = incluirDescendientes ? arbolDeBodega(empresaId, nodo).subarbol(nodoId) : Set.of(nodoId);
        return ubicacionMapper.toResponseList(ubicacionRepository.findByNodoIdInAndActivoTrueOrderByCodigo(ids));
    }

    private ArbolEstructura arbolDeBodega(Long empresaId, NodoEstructura nodo) {
        return new ArbolEstructura(
                nodoRepository.findByEmpresaIdAndBodegaIdAndActivoTrue(empresaId, nodo.getBodega().getId()));
    }

    private NodoArbolResponse rama(ArbolEstructura arbol, NodoEstructura nodo, Map<Long, Long> ubicaciones) {
        return new NodoArbolResponse(nodoMapper.toResponse(nodo), ubicaciones.getOrDefault(nodo.getId(), 0L),
                arbol.hijos(nodo.getId()).stream().map(h -> rama(arbol, h, ubicaciones)).toList());
    }
}
