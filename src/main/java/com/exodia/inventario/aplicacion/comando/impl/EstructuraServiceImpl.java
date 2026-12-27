package com.exodia.inventario.aplicacion.comando.impl;

import com.exodia.inventario.domain.servicio.CodigosImpresos;
import com.exodia.inventario.aplicacion.comando.EstructuraService;
import com.exodia.inventario.aplicacion.comando.FabricaNodos;
import com.exodia.inventario.aplicacion.comando.UbicacionService;
import com.exodia.inventario.aplicacion.comando.VerificadorCodigoLibre;
import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.domain.modelo.estructura.NodoEstructura;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.exception.EstructuraConflictoException;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.interfaz.dto.request.ActualizarNodoRequest;
import com.exodia.inventario.interfaz.dto.request.CrearNodoRequest;
import com.exodia.inventario.interfaz.dto.request.CrearUbicacionEnNodoRequest;
import com.exodia.inventario.interfaz.dto.request.CrearUbicacionRequest;
import com.exodia.inventario.interfaz.dto.response.NodoResponse;
import com.exodia.inventario.interfaz.dto.response.UbicacionResponse;
import com.exodia.inventario.interfaz.mapper.NodoEstructuraMapper;
import com.exodia.inventario.repository.catalogo.BodegaRepository;
import com.exodia.inventario.repository.catalogo.UbicacionRepository;
import com.exodia.inventario.repository.estructura.NodoEstructuraRepository;
import com.exodia.inventario.repository.projection.ResumenStockNodoProjection;
import jakarta.persistence.OptimisticLockException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class EstructuraServiceImpl implements EstructuraService {

    private static final int MAX_CODIGO_UBICACION = 50;

    private final NodoEstructuraRepository nodoRepository;
    private final BodegaRepository bodegaRepository;
    private final UbicacionRepository ubicacionRepository;
    private final UbicacionService ubicacionService;
    private final FabricaNodos fabrica;
    private final VerificadorCodigoLibre verificador;
    private final NodoEstructuraMapper mapper;

    @Override
    @Transactional
    public NodoResponse crearNodo(Long empresaId, CrearNodoRequest request) {
        Bodega bodega = bodegaRepository.findById(request.bodegaId())
                .filter(b -> b.getEmpresa().getId().equals(empresaId))
                .filter(b -> Boolean.TRUE.equals(b.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Bodega", request.bodegaId()));
        NodoEstructura padre = null;
        if (request.padreId() != null) {
            padre = nodoActivo(empresaId, request.padreId());
            if (!padre.getBodega().getId().equals(bodega.getId())) {
                throw new OperacionInvalidaException("El nodo padre es de otra bodega");
            }
        }
        String segmento = fabrica.segmento(request.tipo(), request.segmento());
        return mapper.toResponse(fabrica.crear(bodega, padre, request.tipo(), segmento,
                request.nombre(), request.codigoBarras(), request.orden()));
    }

    @Override
    @Transactional
    public NodoResponse actualizarNodo(Long empresaId, Long nodoId, ActualizarNodoRequest request) {
        NodoEstructura nodo = nodoActivo(empresaId, nodoId);
        if (!request.version().equals(nodo.getVersion())) {
            throw new OptimisticLockException("El nodo " + nodoId + " cambio desde la version " + request.version());
        }
        if (request.codigoBarras() != null && !request.codigoBarras().isBlank()
                && !request.codigoBarras().strip().equals(nodo.getCodigoBarras())) {
            fabrica.bloquear(nodo.getBodega().getId());
            verificador.exigirLibreParaNodo(empresaId, request.codigoBarras().strip(), nodo.getId());
            nodo.setCodigoBarras(request.codigoBarras().strip());
        }
        if (request.nombre() != null && !request.nombre().isBlank()) nodo.setNombre(request.nombre().strip());
        if (request.orden() != null) nodo.setOrden(request.orden());
        return mapper.toResponse(nodoRepository.saveAndFlush(nodo));
    }

    @Override
    @Transactional
    public void desactivarNodo(Long empresaId, Long nodoId) {
        NodoEstructura nodo = nodoActivo(empresaId, nodoId);
        fabrica.bloquear(nodo.getBodega().getId());
        ResumenStockNodoProjection stock = nodoRepository.resumenStock(List.of(nodoId));
        if (stock.getContenedores() > 0 || stock.getCantidad().compareTo(BigDecimal.ZERO) > 0) {
            throw new EstructuraConflictoException("El nodo " + nodo.getCodigo() + " tiene existencias");
        }
        if (nodoRepository.existsByPadreIdAndActivoTrue(nodoId)) {
            throw new EstructuraConflictoException("El nodo " + nodo.getCodigo() + " tiene nodos hijos activos");
        }
        if (ubicacionRepository.existsByNodoIdAndActivoTrue(nodoId)) {
            throw new EstructuraConflictoException("El nodo " + nodo.getCodigo() + " tiene ubicaciones activas");
        }
        nodo.setActivo(false);
        nodoRepository.save(nodo);
    }

    @Override
    @Transactional
    public UbicacionResponse crearUbicacion(Long empresaId, Long nodoId, CrearUbicacionEnNodoRequest request) {
        NodoEstructura nodo = nodoActivo(empresaId, nodoId);
        String codigo = request.codigo() != null && !request.codigo().isBlank() ? request.codigo().strip() : null;
        if (codigo == null) {
            if (request.posicion() == null || request.posicion().isBlank()) {
                throw new OperacionInvalidaException("Indica el codigo o la posicion de la ubicacion");
            }
            codigo = nodo.getCodigo() + "-" + request.posicion().strip();
        }
        if (codigo.length() > MAX_CODIGO_UBICACION) {
            throw new OperacionInvalidaException("El codigo " + codigo + " supera " + MAX_CODIGO_UBICACION
                    + " caracteres; indica uno mas corto");
        }
        String barras = request.codigoBarras() != null && !request.codigoBarras().isBlank()
                ? request.codigoBarras().strip() : CodigosImpresos.enBodega(nodo.getBodega().getCodigo(), codigo);
        return ubicacionService.crear(empresaId, new CrearUbicacionRequest(
                nodo.getBodega().getId(), codigo,
                request.nombre() != null && !request.nombre().isBlank() ? request.nombre().strip() : codigo,
                barras, request.tipoUbicacion(), null, null, null, null, null, request.posicion(),
                request.tipoZona(), request.ambiente(), request.anchoCm(), request.altoCm(), request.profundidadCm(),
                request.volumenMaximoM3(), request.pesoMaximoKg(), request.permitePicking(), request.permiteReserva(),
                request.permiteCuarentena(), nodoId, request.maximoContenedores()));
    }

    private NodoEstructura nodoActivo(Long empresaId, Long nodoId) {
        return nodoRepository.findByIdAndEmpresaId(nodoId, empresaId)
                .filter(n -> Boolean.TRUE.equals(n.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Nodo de estructura", nodoId));
    }
}
