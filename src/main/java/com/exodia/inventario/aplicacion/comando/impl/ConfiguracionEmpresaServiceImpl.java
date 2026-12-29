package com.exodia.inventario.aplicacion.comando.impl;

import com.exodia.inventario.domain.enums.MetodoCosto;
import com.exodia.inventario.domain.enums.ModoAprobacionAjuste;
import com.exodia.inventario.aplicacion.comando.ConfiguracionEmpresaService;
import com.exodia.inventario.domain.modelo.catalogo.Empresa;
import com.exodia.inventario.domain.modelo.extension.ConfiguracionEmpresa;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.interfaz.dto.request.ActualizarConfiguracionEmpresaRequest;
import com.exodia.inventario.interfaz.dto.response.ConfiguracionEmpresaResponse;
import com.exodia.inventario.interfaz.mapper.ConfiguracionEmpresaMapper;
import com.exodia.inventario.repository.catalogo.EmpresaRepository;
import com.exodia.inventario.repository.extension.ConfiguracionEmpresaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class ConfiguracionEmpresaServiceImpl implements ConfiguracionEmpresaService {

    private static final Set<String> POLITICAS_VALIDAS = Set.of("FEFO", "FIFO");

    private final ConfiguracionEmpresaRepository configuracionEmpresaRepository;
    private final EmpresaRepository empresaRepository;
    private final ConfiguracionEmpresaMapper configuracionEmpresaMapper;

    @Value("${inventario.ajuste.aprobacion-inicial:SIEMPRE}")
    private ModoAprobacionAjuste aprobacionInicial = ModoAprobacionAjuste.SIEMPRE;

    @Override
    @Transactional
    public ConfiguracionEmpresaResponse obtenerOCrear(Long empresaId) {
        ConfiguracionEmpresa config = obtenerEntidadOCrear(empresaId);
        return configuracionEmpresaMapper.toResponse(config);
    }

    @Override
    @Transactional
    public ConfiguracionEmpresaResponse actualizar(Long empresaId,
                                                     ActualizarConfiguracionEmpresaRequest request) {
        ConfiguracionEmpresa config = obtenerEntidadOCrear(empresaId);

        if (request.expiracionReservaHoras() != null) {
            config.setExpiracionReservaHoras(request.expiracionReservaHoras());
        }
        if (request.diasAlertaVencimiento() != null) {
            config.setDiasAlertaVencimiento(request.diasAlertaVencimiento());
        }
        if (request.diasAlertaCritica() != null) {
            config.setDiasAlertaCritica(request.diasAlertaCritica());
        }
        if (config.getDiasAlertaCritica() > config.getDiasAlertaVencimiento()) {
            if (request.diasAlertaCritica() != null) {
                throw new OperacionInvalidaException("Los días críticos no pueden superar los días de alerta");
            }
            config.setDiasAlertaCritica(config.getDiasAlertaVencimiento());
        }
        if (request.venderVencidos() != null) {
            config.setVenderVencidos(request.venderVencidos());
        }
        if (request.reusarCodigo() != null) {
            config.setReusarCodigo(request.reusarCodigo());
        }
        if (request.reservarTraslados() != null) {
            config.setReservarTraslados(request.reservarTraslados());
        }
        if (request.qrComoEnlace() != null) {
            config.setQrComoEnlace(request.qrComoEnlace());
        }
        if (request.barcodePrefijo() != null) {
            config.setBarcodePrefijo(request.barcodePrefijo());
        }
        if (request.barcodeLongitudPadding() != null) {
            config.setBarcodeLongitudPadding(request.barcodeLongitudPadding());
        }
        if (request.metodoCosto() != null
                && !MetodoCosto.PROMEDIO_PONDERADO.name().equals(request.metodoCosto())) {
            throw new OperacionInvalidaException("Inventario solo cuesta por promedio ponderado");
        }
        // Quien ya la tiene la conserva al guardar el resto del formulario; nadie la puede elegir.
        if (request.politicaSalida() != null && !request.politicaSalida().equals(config.getPoliticaSalida())) {
            if ("MANUAL".equals(request.politicaSalida())) {
                throw new OperacionInvalidaException("La política de salida MANUAL todavía no está disponible: "
                        + "las ventas no pueden indicar de qué contenedor sale cada línea. Elige FEFO o FIFO");
            }
            if (!POLITICAS_VALIDAS.contains(request.politicaSalida())) {
                throw new OperacionInvalidaException(
                        "Política de salida inválida: " + request.politicaSalida()
                                + ". Valores validos: " + POLITICAS_VALIDAS);
            }
            config.setPoliticaSalida(request.politicaSalida());
        }

        if (request.ajusteAprobacion() != null) {
            config.setAjusteAprobacion(request.ajusteAprobacion());
            config.setAjusteUmbralUnidades(request.ajusteUmbralUnidades());
            config.setAjusteUmbralValor(request.ajusteUmbralValor());
        } else {
            if (request.ajusteUmbralUnidades() != null) {
                config.setAjusteUmbralUnidades(request.ajusteUmbralUnidades());
            }
            if (request.ajusteUmbralValor() != null) {
                config.setAjusteUmbralValor(request.ajusteUmbralValor());
            }
        }
        if (config.getAjusteAprobacion() == ModoAprobacionAjuste.SOBRE_UMBRAL
                && config.getAjusteUmbralUnidades() == null && config.getAjusteUmbralValor() == null) {
            throw new OperacionInvalidaException("Para aprobar sobre umbral fija las unidades, el valor o ambos");
        }

        config = configuracionEmpresaRepository.save(config);
        log.info("ConfiguracionEmpresa actualizada para empresa {}", empresaId);

        return configuracionEmpresaMapper.toResponse(config);
    }

    @Override
    @Transactional
    public ConfiguracionEmpresa obtenerEntidadOCrear(Long empresaId) {
        return configuracionEmpresaRepository.findByEmpresaId(empresaId)
                .orElseGet(() -> {
                    // La primera vez no hay fila que bloquear: dos altas simultaneas chocarian.
                    configuracionEmpresaRepository.bloquearAlta("configuracion:" + empresaId);
                    return configuracionEmpresaRepository.findByEmpresaId(empresaId)
                            .orElseGet(() -> crearConfigDefault(empresaId));
                });
    }

    private ConfiguracionEmpresa crearConfigDefault(Long empresaId) {
        Empresa empresa = empresaRepository.findById(empresaId)
                .orElseThrow(() -> new EntidadNoEncontradaException("Empresa", empresaId));

        ConfiguracionEmpresa config = ConfiguracionEmpresa.builder()
                .empresa(empresa)
                .ajusteAprobacion(aprobacionInicial)
                .build();

        config = configuracionEmpresaRepository.save(config);
        log.info("ConfiguracionEmpresa creada con defaults para empresa {}", empresaId);

        return config;
    }
}
