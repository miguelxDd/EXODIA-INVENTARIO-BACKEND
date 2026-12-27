package com.exodia.inventario.aplicacion.comando.impl;

import com.exodia.inventario.infraestructura.integracion.ProductoAdapter;
import com.exodia.inventario.aplicacion.comando.ConversionUnidadService;
import com.exodia.inventario.domain.enums.TipoOperacionConversion;
import com.exodia.inventario.domain.modelo.catalogo.ConversionUnidad;
import com.exodia.inventario.domain.modelo.catalogo.Empresa;
import com.exodia.inventario.domain.modelo.catalogo.Unidad;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.interfaz.dto.request.ActualizarConversionUnidadRequest;
import com.exodia.inventario.interfaz.dto.request.CrearConversionUnidadRequest;
import com.exodia.inventario.interfaz.dto.response.ConversionUnidadResponse;
import com.exodia.inventario.interfaz.mapper.ConversionUnidadMapper;
import com.exodia.inventario.repository.catalogo.ConversionUnidadRepository;
import com.exodia.inventario.repository.catalogo.EmpresaRepository;
import com.exodia.inventario.repository.catalogo.UnidadRepository;
import com.exodia.inventario.aplicacion.comando.uso.VerificadorUso;
import com.exodia.inventario.exception.ConversionNoEncontradaException;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.interfaz.dto.response.CalculoConversionResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class ConversionUnidadServiceImpl implements ConversionUnidadService {

    private final ProductoAdapter productoAdapter;
    private final ConversionUnidadRepository conversionUnidadRepository;
    private final UnidadRepository unidadRepository;
    private final EmpresaRepository empresaRepository;
    private final ConversionUnidadMapper conversionUnidadMapper;
    private final VerificadorUso<ConversionUnidad> usoConversion;

    @Override
    @Transactional
    public ConversionUnidadResponse crear(Long empresaId, CrearConversionUnidadRequest request) {
        if (request.productoId() != null) {
            productoAdapter.verificarProducto(empresaId, request.productoId(), null);
        }
        Empresa empresa = empresaRepository.findById(empresaId)
                .orElseThrow(() -> new EntidadNoEncontradaException("Empresa", empresaId));

        Unidad unidadOrigen = unidadRepository.findById(request.unidadOrigenId())
                .filter(u -> u.getEmpresa().getId().equals(empresaId))
                .orElseThrow(() -> new EntidadNoEncontradaException("Unidad origen", request.unidadOrigenId()));

        Unidad unidadDestino = unidadRepository.findById(request.unidadDestinoId())
                .filter(u -> u.getEmpresa().getId().equals(empresaId))
                .orElseThrow(() -> new EntidadNoEncontradaException("Unidad destino", request.unidadDestinoId()));

        ConversionUnidad conversion = ConversionUnidad.builder()
                .empresa(empresa)
                .unidadOrigen(unidadOrigen)
                .unidadDestino(unidadDestino)
                .factorConversion(request.factorConversion())
                .tipoOperacion(TipoOperacionConversion.valueOf(request.tipoOperacion()))
                .productoId(request.productoId())
                .build();

        conversion = conversionUnidadRepository.save(conversion);
        log.info("Conversion de unidad creada: {} -> {} para empresa {}",
                unidadOrigen.getCodigo(), unidadDestino.getCodigo(), empresaId);
        return conversionUnidadMapper.toResponse(conversion);
    }

    @Override
    @Transactional(readOnly = true)
    public ConversionUnidadResponse obtenerPorId(Long empresaId, Long conversionId) {
        ConversionUnidad conversion = buscarConversion(empresaId, conversionId);
        return conversionUnidadMapper.toResponse(conversion);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ConversionUnidadResponse> listarPorEmpresa(Long empresaId) {
        List<ConversionUnidad> conversiones = conversionUnidadRepository.findByEmpresaIdAndActivoTrue(empresaId);
        return conversionUnidadMapper.toResponseList(conversiones);
    }

    @Override
    @Transactional
    public ConversionUnidadResponse actualizar(Long empresaId, Long conversionId,
                                                ActualizarConversionUnidadRequest request) {
        ConversionUnidad conversion = buscarConversion(empresaId, conversionId);

        if (request.factorConversion() != null) {
            conversion.setFactorConversion(request.factorConversion());
        }
        if (request.tipoOperacion() != null) {
            conversion.setTipoOperacion(TipoOperacionConversion.valueOf(request.tipoOperacion()));
        }

        conversion = conversionUnidadRepository.save(conversion);
        log.info("Conversion de unidad {} actualizada", conversionId);
        return conversionUnidadMapper.toResponse(conversion);
    }

    @Override
    @Transactional
    public void desactivar(Long empresaId, Long conversionId) {
        ConversionUnidad conversion = buscarConversion(empresaId, conversionId);
        usoConversion.exigirSinUso(conversion);
        conversion.setActivo(false);
        conversionUnidadRepository.save(conversion);
        log.info("Conversion de unidad {} desactivada", conversionId);
    }

    @Override
    @Transactional(readOnly = true)
    public CalculoConversionResponse calcular(Long empresaId, Long unidadOrigenId, Long unidadDestinoId,
                                              Long productoId, java.math.BigDecimal cantidad) {
        if (cantidad.signum() <= 0) {
            throw new OperacionInvalidaException("La cantidad debe ser mayor a cero");
        }
        ConversionUnidad regla = java.util.Optional.ofNullable(productoId)
                .flatMap(p -> conversionUnidadRepository.findByEmpresaIdAndUnidadOrigenIdAndUnidadDestinoIdAndProductoId(
                        empresaId, unidadOrigenId, unidadDestinoId, p))
                .filter(ConversionUnidad::getActivo)
                .or(() -> conversionUnidadRepository
                        .findByEmpresaIdAndUnidadOrigenIdAndUnidadDestinoIdAndProductoIdIsNull(
                                empresaId, unidadOrigenId, unidadDestinoId)
                        .filter(ConversionUnidad::getActivo))
                .orElseThrow(() -> new ConversionNoEncontradaException(unidadOrigenId, unidadDestinoId));
        return new CalculoConversionResponse(regla.getId(), regla.getFactorConversion(),
                regla.getTipoOperacion().name(), cantidad, regla.convertir(cantidad), regla.getProductoId() != null);
    }

    private ConversionUnidad buscarConversion(Long empresaId, Long conversionId) {
        return conversionUnidadRepository.findById(conversionId)
                .filter(c -> c.getEmpresa().getId().equals(empresaId))
                .filter(c -> Boolean.TRUE.equals(c.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("ConversionUnidad", conversionId));
    }
}
