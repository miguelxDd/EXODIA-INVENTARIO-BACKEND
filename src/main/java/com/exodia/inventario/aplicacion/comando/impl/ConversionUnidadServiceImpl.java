package com.exodia.inventario.aplicacion.comando.impl;

import com.exodia.inventario.aplicacion.comando.unidad.AdministracionUnidades;
import com.exodia.inventario.exception.ConversionesEnCatalogoException;
import com.exodia.inventario.infraestructura.integracion.ProductoAdapter;
import com.exodia.inventario.aplicacion.comando.ConversionUnidadService;
import com.exodia.inventario.aplicacion.comando.unidad.LocalizadorUnidad;
import com.exodia.inventario.domain.servicio.EquivalenciaUnidad;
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
    private final AdministracionUnidades administracion;
    private final ConversionUnidadRepository conversionUnidadRepository;
    private final EmpresaRepository empresaRepository;
    private final ConversionUnidadMapper conversionUnidadMapper;
    private final VerificadorUso<ConversionUnidad> usoConversion;
    private final EquivalenciaUnidad equivalencias;
    private final LocalizadorUnidad unidades;
    private final com.exodia.inventario.aplicacion.consulta.Rotulos rotulos;

    @Override
    @Transactional
    public ConversionUnidadResponse crear(Long empresaId, CrearConversionUnidadRequest request) {
        exigirLocal();
        if (request.productoId() != null) {
            productoAdapter.verificarProducto(empresaId, request.productoId(), null);
        }
        Empresa empresa = empresaRepository.findById(empresaId)
                .orElseThrow(() -> new EntidadNoEncontradaException("Empresa", empresaId));

        Unidad unidadOrigen = unidades.buscar(empresaId, request.unidadOrigenId())
                .filter(u -> u.getEmpresa().getId().equals(empresaId))
                .orElseThrow(() -> new EntidadNoEncontradaException("Unidad origen", request.unidadOrigenId()));

        Unidad unidadDestino = unidades.buscar(empresaId, request.unidadDestinoId())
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
    public List<ConversionUnidadResponse> listarPorEmpresa(Long empresaId, boolean incluirInactivas) {
        List<ConversionUnidad> conversiones = incluirInactivas
                ? conversionUnidadRepository.findByEmpresaIdOrderById(empresaId)
                : conversionUnidadRepository.findByEmpresaIdAndActivoTrue(empresaId);
        return conversionUnidadMapper.toResponseList(conversiones);
    }

    @Override
    @Transactional
    public ConversionUnidadResponse actualizar(Long empresaId, Long conversionId,
                                                ActualizarConversionUnidadRequest request) {
        exigirLocal();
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
        exigirLocal();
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
        var resolucion = equivalencias.explicar(empresaId, productoId, unidadOrigenId, unidadDestinoId)
                .orElseThrow(() -> new ConversionNoEncontradaException(
                        rotulos.unidad(empresaId, unidadOrigenId), rotulos.unidad(empresaId, unidadDestinoId)));
        var regla = resolucion.regla();
        var resultado = resolucion.equivalencia().convertir(cantidad, 6);
        if (regla == null) {
            return new CalculoConversionResponse(null, resolucion.equivalencia().factor(),
                    TipoOperacionConversion.MULTIPLICAR.name(), cantidad, resultado, false);
        }
        var tipo = resolucion.inversa() ? regla.tipo().opuesta() : regla.tipo();
        return new CalculoConversionResponse(regla.id(), regla.factor(), tipo.name(), cantidad, resultado,
                regla.productoId() != null);
    }

    private void exigirLocal() {
        if (administracion.enCatalogo()) {
            throw new ConversionesEnCatalogoException();
        }
    }

    private ConversionUnidad buscarConversion(Long empresaId, Long conversionId) {
        return conversionUnidadRepository.findById(conversionId)
                .filter(c -> c.getEmpresa().getId().equals(empresaId))
                .filter(c -> Boolean.TRUE.equals(c.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("ConversionUnidad", conversionId));
    }
}
