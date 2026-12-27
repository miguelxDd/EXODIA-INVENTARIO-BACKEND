package com.exodia.inventario.aplicacion.comando.merma;

import com.exodia.inventario.domain.modelo.extension.ConfigMerma;
import com.exodia.inventario.exception.OperacionInvalidaException;
import com.exodia.inventario.repository.extension.ConfigMermaRepository;
import com.exodia.inventario.repository.extension.ConfiguracionProductoRepository;
import com.exodia.inventario.repository.extension.RegistroMermaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;

/** Cuánto se puede dar de baja: la regla más concreta de la empresa o, sin ella, la tolerancia del producto. */
@Component
@RequiredArgsConstructor
public class LimitesMerma {

    private final ConfigMermaRepository configMermaRepository;
    private final ConfiguracionProductoRepository configuracionProductoRepository;
    private final RegistroMermaRepository registroMermaRepository;

    /**
     * @param maximo          nulo si no hay tope de cantidad
     * @param ultimaEnVentana fecha que impide otra merma por frecuencia; nulo si no la hay
     */
    public record Limite(ConfigMerma config, BigDecimal porcentaje, BigDecimal maximo,
                         OffsetDateTime ultimaEnVentana) {
    }

    public ConfigMerma aplicable(Long empresaId, Long productoId, Long bodegaId) {
        return buscar(empresaId, productoId, bodegaId)
                .or(() -> buscar(empresaId, productoId, null))
                .or(() -> buscar(empresaId, null, null))
                .orElse(null);
    }

    public Limite calcular(Long empresaId, Long productoId, Long bodegaId, BigDecimal disponible) {
        ConfigMerma config = aplicable(empresaId, productoId, bodegaId);
        if (config == null) {
            BigDecimal tolerancia = tolerancia(empresaId, productoId);
            return new Limite(null, tolerancia, porciento(disponible, tolerancia), null);
        }
        BigDecimal maximo = porciento(disponible, config.getPorcentajeMerma());
        if (config.getCantidadFijaMerma() != null) {
            maximo = maximo == null ? config.getCantidadFijaMerma() : maximo.min(config.getCantidadFijaMerma());
        }
        OffsetDateTime ultima = null;
        if (config.getFrecuenciaDias() != null && config.getFrecuenciaDias() > 0) {
            ultima = registroMermaRepository.findUltimaMermaDentroDeVentana(empresaId, productoId, bodegaId,
                            OffsetDateTime.now().minusDays(config.getFrecuenciaDias()))
                    .map(r -> r.getCreadoEn()).orElse(null);
        }
        return new Limite(config, config.getPorcentajeMerma(), maximo, ultima);
    }

    public ConfigMerma validar(Long empresaId, Long productoId, Long bodegaId, BigDecimal cantidad,
                               BigDecimal disponible) {
        Limite limite = calcular(empresaId, productoId, bodegaId, disponible);
        ConfigMerma config = limite.config();
        if (config == null) {
            if (limite.maximo() != null && cantidad.compareTo(limite.maximo()) > 0) {
                throw new OperacionInvalidaException(String.format(
                        "Merma (%s) excede la tolerancia del producto (%s%% = %s)",
                        cantidad, limite.porcentaje(), limite.maximo()));
            }
            return null;
        }
        BigDecimal porPorcentaje = porciento(disponible, config.getPorcentajeMerma());
        if (porPorcentaje != null && cantidad.compareTo(porPorcentaje) > 0) {
            throw new OperacionInvalidaException(String.format(
                    "Merma (%s) excede el porcentaje configurado (%s%% = %s) para config %d",
                    cantidad, config.getPorcentajeMerma(), porPorcentaje, config.getId()));
        }
        if (config.getCantidadFijaMerma() != null && cantidad.compareTo(config.getCantidadFijaMerma()) > 0) {
            throw new OperacionInvalidaException(String.format(
                    "Merma (%s) excede la cantidad fija configurada (%s) para config %d",
                    cantidad, config.getCantidadFijaMerma(), config.getId()));
        }
        if (limite.ultimaEnVentana() != null) {
            throw new OperacionInvalidaException(String.format(
                    "Ya se registro merma para producto %d dentro de los ultimos %d dias (ultima: %s)",
                    productoId, config.getFrecuenciaDias(), limite.ultimaEnVentana()));
        }
        return config;
    }

    private java.util.Optional<ConfigMerma> buscar(Long empresaId, Long productoId, Long bodegaId) {
        return configMermaRepository.findFirstByEmpresaIdAndActivoTrueAndProductoIdAndBodegaIdOrderByIdAsc(
                empresaId, productoId, bodegaId);
    }

    private BigDecimal tolerancia(Long empresaId, Long productoId) {
        return configuracionProductoRepository.findByEmpresaIdAndProductoId(empresaId, productoId)
                .map(c -> c.getToleranciaMerma())
                .filter(t -> t.signum() > 0)
                .orElse(null);
    }

    private static BigDecimal porciento(BigDecimal disponible, BigDecimal porcentaje) {
        if (porcentaje == null || disponible.signum() <= 0) {
            return null;
        }
        return disponible.multiply(porcentaje).divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP);
    }
}
