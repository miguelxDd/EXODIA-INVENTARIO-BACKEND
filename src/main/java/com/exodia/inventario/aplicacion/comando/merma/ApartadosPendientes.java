package com.exodia.inventario.aplicacion.comando.merma;

import com.exodia.inventario.domain.enums.MotivoMermaCodigo;
import com.exodia.inventario.domain.enums.TipoZona;
import com.exodia.inventario.domain.modelo.extension.ApartadoMerma;
import com.exodia.inventario.repository.extension.ApartadoMermaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Optional;

/** Un apartado sigue vigente mientras su contenedor permanezca en la zona de merma. */
@Component
@RequiredArgsConstructor
public class ApartadosPendientes {

    private final ApartadoMermaRepository repository;

    public BigDecimal de(Long contenedorId) {
        return repository.pendientesDe(contenedorId, TipoZona.MERMA).stream()
                .map(ApartadoMerma::pendiente).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public Optional<MotivoMermaCodigo> motivo(Long contenedorId) {
        return repository.pendientesDe(contenedorId, TipoZona.MERMA).stream()
                .map(ApartadoMerma::getMotivoCodigo).findFirst();
    }

    public void darDeBaja(Long contenedorId, BigDecimal cantidad) {
        BigDecimal restante = cantidad;
        for (ApartadoMerma apartado : repository.pendientesDe(contenedorId, TipoZona.MERMA)) {
            BigDecimal parte = restante.min(apartado.pendiente());
            apartado.setCantidadBaja(apartado.getCantidadBaja().add(parte));
            restante = restante.subtract(parte);
        }
    }
}
