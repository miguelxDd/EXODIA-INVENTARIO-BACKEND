package com.exodia.inventario.aplicacion.comando.impl;

import com.exodia.inventario.aplicacion.comando.unidad.BloqueoProducto;
import com.exodia.inventario.infraestructura.integracion.ProductoAdapter;
import com.exodia.inventario.aplicacion.comando.MaximoMinimoService;
import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.domain.modelo.catalogo.Empresa;
import com.exodia.inventario.domain.modelo.catalogo.Unidad;
import com.exodia.inventario.domain.modelo.extension.MaximoMinimo;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.interfaz.dto.request.ActualizarMaximoMinimoRequest;
import com.exodia.inventario.interfaz.dto.request.CrearMaximoMinimoRequest;
import com.exodia.inventario.interfaz.dto.response.MaximoMinimoResponse;
import com.exodia.inventario.interfaz.mapper.MaximoMinimoMapper;
import com.exodia.inventario.repository.catalogo.BodegaRepository;
import com.exodia.inventario.repository.catalogo.EmpresaRepository;
import com.exodia.inventario.aplicacion.comando.unidad.LocalizadorUnidad;
import com.exodia.inventario.repository.extension.MaximoMinimoRepository;
import com.exodia.inventario.aplicacion.comando.SaldoMaximoMinimo;
import com.exodia.inventario.domain.enums.EstadoStock;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class MaximoMinimoServiceImpl implements MaximoMinimoService {

    private final com.exodia.inventario.aplicacion.acceso.AlcanceBodegas alcanceBodegas;
    private final BloqueoProducto bloqueoProducto;
    private final ProductoAdapter productoAdapter;
    private final MaximoMinimoRepository maximoMinimoRepository;
    private final EmpresaRepository empresaRepository;
    private final BodegaRepository bodegaRepository;
    private final LocalizadorUnidad unidades;
    private final MaximoMinimoMapper maximoMinimoMapper;
    private final SaldoMaximoMinimo saldos;
    private final com.exodia.inventario.aplicacion.consulta.Rotulos rotulos;

    @Override
    @Transactional
    public MaximoMinimoResponse crear(Long empresaId, CrearMaximoMinimoRequest request) {
        bloqueoProducto.exigirLibre(empresaId, List.of(request.productoId()));
        productoAdapter.verificarProducto(empresaId, request.productoId(), request.unidadId());
        Empresa empresa = empresaRepository.findById(empresaId)
                .orElseThrow(() -> new EntidadNoEncontradaException("Empresa", empresaId));

        Bodega bodega = bodegaRepository.findById(request.bodegaId())
                .filter(b -> b.getEmpresa().getId().equals(empresaId))
                .filter(b -> Boolean.TRUE.equals(b.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Bodega", request.bodegaId()));

        Unidad unidad = unidades.buscar(empresaId, request.unidadId())
                .filter(u -> u.getEmpresa().getId().equals(empresaId))
                .filter(u -> Boolean.TRUE.equals(u.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Unidad", request.unidadId()));

        // Hay una sola fila por producto y bodega: la desactivada se reutiliza.
        MaximoMinimo maxMin = maximoMinimoRepository
                .findByEmpresaIdAndProductoIdAndBodegaId(empresaId, request.productoId(), request.bodegaId())
                .orElseGet(() -> MaximoMinimo.builder()
                        .empresa(empresa)
                        .productoId(request.productoId())
                        .bodega(bodega)
                        .build());
        if (maxMin.getId() != null && Boolean.TRUE.equals(maxMin.getActivo())) {
            throw new OperacionInvalidaException("Ya existe una regla de máximo y mínimo para "
                    + rotulos.producto(empresaId, request.productoId()) + " en la bodega " + bodega.getCodigo());
        }
        if (request.stockMinimo().compareTo(request.stockMaximo()) > 0) {
            throw new OperacionInvalidaException(
                    "El stock mínimo no puede ser mayor que el stock máximo");
        }

        boolean reactivada = maxMin.getId() != null;
        maxMin.setActivo(true);
        maxMin.setUnidad(unidad);
        maxMin.setStockMinimo(request.stockMinimo());
        maxMin.setStockMaximo(request.stockMaximo());
        maxMin.setPuntoReorden(request.puntoReorden());
        maxMin = maximoMinimoRepository.save(maxMin);
        if (reactivada) {
            maximoMinimoRepository.rearmarAviso(maxMin.getId());
        }

        log.info("MaximoMinimo creado: producto={}, bodega={}, min={}, max={}",
                request.productoId(), bodega.getCodigo(),
                request.stockMinimo(), request.stockMaximo());

        return conSaldo(empresaId, maxMin);
    }

    @Override
    @Transactional(readOnly = true)
    public MaximoMinimoResponse obtenerPorId(Long empresaId, Long id) {
        MaximoMinimo maxMin = maximoMinimoRepository.findById(id)
                .filter(m -> m.getEmpresa().getId().equals(empresaId))
                .filter(m -> Boolean.TRUE.equals(m.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("MaximoMinimo", id));
        return conSaldo(empresaId, maxMin);
    }

    @Override
    @Transactional(readOnly = true)
    public List<MaximoMinimoResponse> listar(Long empresaId, Long bodegaId, Long productoId, EstadoStock estado) {
        List<MaximoMinimo> reglas = maximoMinimoRepository.buscar(empresaId, bodegaId, productoId);
        var actuales = saldos.de(empresaId, bodegaId, productoId);
        var visibles = alcanceBodegas.visibles(empresaId);
        return reglas.stream()
                .filter(m -> visibles.isEmpty() || visibles.contains(m.getBodega().getId()))
                .map(m -> conSaldo(m, actuales.de(m)))
                .filter(r -> estado == null || r.estado() == estado)
                .toList();
    }

    @Override
    @Transactional
    public MaximoMinimoResponse actualizar(Long empresaId, Long id, ActualizarMaximoMinimoRequest request) {
        MaximoMinimo maxMin = maximoMinimoRepository.findById(id)
                .filter(m -> m.getEmpresa().getId().equals(empresaId))
                .filter(m -> Boolean.TRUE.equals(m.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("MaximoMinimo", id));

        bloqueoProducto.exigirLibre(empresaId, List.of(maxMin.getProductoId()));
        if (request.stockMinimo() != null) {
            maxMin.setStockMinimo(request.stockMinimo());
        }
        if (request.stockMaximo() != null) {
            maxMin.setStockMaximo(request.stockMaximo());
        }
        if (request.puntoReorden() != null) {
            maxMin.setPuntoReorden(request.puntoReorden());
        }
        if (request.limpiar() != null) {
            for (String campo : request.limpiar()) {
                if (!"puntoReorden".equals(campo)) {
                    throw new OperacionInvalidaException("No se puede vaciar el campo " + campo);
                }
                maxMin.setPuntoReorden(null);
            }
        }

        if (maxMin.getStockMinimo().compareTo(maxMin.getStockMaximo()) > 0) {
            throw new OperacionInvalidaException(
                    "El stock mínimo no puede ser mayor que el stock máximo");
        }

        maxMin = maximoMinimoRepository.save(maxMin);
        if (request.stockMinimo() != null) {
            maximoMinimoRepository.rearmarAviso(maxMin.getId());
        }
        return conSaldo(empresaId, maxMin);
    }

    @Override
    @Transactional
    public void desactivar(Long empresaId, Long id) {
        MaximoMinimo maxMin = maximoMinimoRepository.findById(id)
                .filter(m -> m.getEmpresa().getId().equals(empresaId))
                .filter(m -> Boolean.TRUE.equals(m.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("MaximoMinimo", id));

        maxMin.setActivo(false);
        maximoMinimoRepository.save(maxMin);

        log.info("MaximoMinimo {} desactivado", id);
    }

    private MaximoMinimoResponse conSaldo(Long empresaId, MaximoMinimo regla) {
        return conSaldo(regla, saldos.de(empresaId, regla.getBodega().getId(), regla.getProductoId()).de(regla));
    }

    private MaximoMinimoResponse conSaldo(MaximoMinimo regla, BigDecimal saldo) {
        return maximoMinimoMapper.toResponse(regla)
                .conSaldo(saldo, EstadoStock.de(saldo, regla.getStockMinimo(), regla.getStockMaximo()));
    }
}
