package com.exodia.inventario.aplicacion.comando.impl;

import com.exodia.inventario.aplicacion.consulta.Rotulos;
import com.exodia.inventario.infraestructura.integracion.ProductoAdapter;
import com.exodia.inventario.aplicacion.comando.ConfigMermaService;
import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.domain.modelo.catalogo.Empresa;
import com.exodia.inventario.domain.modelo.extension.ConfigMerma;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.interfaz.dto.request.ActualizarConfigMermaRequest;
import com.exodia.inventario.interfaz.dto.request.CrearConfigMermaRequest;
import com.exodia.inventario.interfaz.dto.response.ConfigMermaResponse;
import com.exodia.inventario.interfaz.mapper.ConfigMermaMapper;
import com.exodia.inventario.repository.catalogo.BodegaRepository;
import com.exodia.inventario.repository.catalogo.EmpresaRepository;
import com.exodia.inventario.repository.extension.ConfigMermaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class ConfigMermaServiceImpl implements ConfigMermaService {

    private final com.exodia.inventario.aplicacion.acceso.AlcanceBodegas alcanceBodegas;
    private final ProductoAdapter productoAdapter;
    private final ConfigMermaRepository configMermaRepository;
    private final EmpresaRepository empresaRepository;
    private final BodegaRepository bodegaRepository;
    private final ConfigMermaMapper configMermaMapper;
    private final Rotulos rotulos;

    @Override
    @Transactional
    public ConfigMermaResponse crear(Long empresaId, CrearConfigMermaRequest request) {
        if (request.productoId() != null) {
            productoAdapter.verificarProducto(empresaId, request.productoId(), null);
        }
        Empresa empresa = empresaRepository.findById(empresaId)
                .orElseThrow(() -> new EntidadNoEncontradaException("Empresa", empresaId));

        Bodega bodega = null;
        if (request.bodegaId() == null) alcanceBodegas.exigirTodaLaEmpresa();
        if (request.bodegaId() != null) {
            bodega = bodegaRepository.findById(request.bodegaId())
                    .filter(b -> b.getEmpresa().getId().equals(empresaId))
                    .filter(b -> Boolean.TRUE.equals(b.getActivo()))
                    .orElseThrow(() -> new EntidadNoEncontradaException("Bodega", request.bodegaId()));
        }

        configMermaRepository.findByEmpresaIdAndProductoIdAndBodegaIdAndActivoTrue(
                empresaId, request.productoId(), request.bodegaId())
                .ifPresent(existing -> {
                    throw new OperacionInvalidaException("Ya existe configuración de merma para el "
                            + rotulos.producto(empresaId, request.productoId())
                            + (existing.getBodega() == null ? "" : " en la bodega " + existing.getBodega().getCodigo()));
                });

        ConfigMerma config = ConfigMerma.builder()
                .empresa(empresa)
                .productoId(request.productoId())
                .bodega(bodega)
                .tipoMerma(request.tipoMerma())
                .porcentajeMerma(request.porcentajeMerma())
                .cantidadFijaMerma(request.cantidadFijaMerma())
                .frecuenciaDias(request.frecuenciaDias())
                .build();

        config = configMermaRepository.save(config);

        log.info("ConfigMerma creada: producto={}, bodega={}, tipo={}",
                request.productoId(), request.bodegaId(), request.tipoMerma());

        return configMermaMapper.toResponse(config);
    }

    @Override
    @Transactional(readOnly = true)
    public ConfigMermaResponse obtenerPorId(Long empresaId, Long id) {
        ConfigMerma config = configMermaRepository.findById(id)
                .filter(c -> c.getEmpresa().getId().equals(empresaId))
                .filter(c -> Boolean.TRUE.equals(c.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("ConfigMerma", id));
        return configMermaMapper.toResponse(config);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ConfigMermaResponse> listarPorEmpresa(Long empresaId) {
        var visibles = alcanceBodegas.visibles(empresaId);
        return configMermaMapper.toResponseList(
                configMermaRepository.findByEmpresaIdAndActivoTrue(empresaId).stream()
                        .filter(c -> visibles.isEmpty() || c.getBodega() == null
                                || visibles.contains(c.getBodega().getId()))
                        .toList());
    }

    @Override
    @Transactional
    public ConfigMermaResponse actualizar(Long empresaId, Long id, ActualizarConfigMermaRequest request) {
        ConfigMerma config = configMermaRepository.findById(id)
                .filter(c -> c.getEmpresa().getId().equals(empresaId))
                .filter(c -> Boolean.TRUE.equals(c.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("ConfigMerma", id));

        if (config.getBodega() == null) alcanceBodegas.exigirTodaLaEmpresa();

        if (request.tipoMerma() != null) {
            config.setTipoMerma(request.tipoMerma());
        }
        if (request.porcentajeMerma() != null) {
            config.setPorcentajeMerma(request.porcentajeMerma());
        }
        if (request.cantidadFijaMerma() != null) {
            config.setCantidadFijaMerma(request.cantidadFijaMerma());
        }
        if (request.frecuenciaDias() != null) {
            config.setFrecuenciaDias(request.frecuenciaDias());
        }

        if (request.limpiar() != null) {
            request.limpiar().forEach(campo -> limpiar(config, campo));
        }

        return configMermaMapper.toResponse(configMermaRepository.save(config));
    }

    private static void limpiar(ConfigMerma config, String campo) {
        switch (campo) {
            case "porcentajeMerma" -> config.setPorcentajeMerma(null);
            case "cantidadFijaMerma" -> config.setCantidadFijaMerma(null);
            case "frecuenciaDias" -> config.setFrecuenciaDias(null);
            default -> throw new OperacionInvalidaException("No se puede vaciar el campo " + campo);
        }
    }

    @Override
    @Transactional
    public void desactivar(Long empresaId, Long id) {
        ConfigMerma config = configMermaRepository.findById(id)
                .filter(c -> c.getEmpresa().getId().equals(empresaId))
                .filter(c -> Boolean.TRUE.equals(c.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("ConfigMerma", id));

        if (config.getBodega() == null) alcanceBodegas.exigirTodaLaEmpresa();

        config.setActivo(false);
        configMermaRepository.save(config);

        log.info("ConfigMerma {} desactivada", id);
    }
}
