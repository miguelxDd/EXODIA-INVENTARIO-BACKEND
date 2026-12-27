package com.exodia.inventario.aplicacion.consulta.lectura;

import com.exodia.inventario.domain.enums.TipoLectura;
import com.exodia.inventario.domain.servicio.CodigosImpresos;
import com.exodia.inventario.interfaz.dto.response.LecturaResponse;
import com.exodia.inventario.repository.catalogo.BodegaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@Order(80)
@RequiredArgsConstructor
public class ResolutorBodega implements ResolutorLectura {

    private final BodegaRepository bodegaRepository;

    @Override
    public Optional<LecturaResponse> resolver(Long empresaId, String codigo) {
        return CodigosImpresos.codigosDeBodega(codigo).stream()
                .flatMap(c -> bodegaRepository.findByEmpresaIdAndCodigo(empresaId, c).stream())
                .filter(b -> Boolean.TRUE.equals(b.getActivo()))
                .findFirst()
                .map(b -> new LecturaResponse(TipoLectura.BODEGA, b.getId(), codigo,
                        "Bodega " + b.getNombre(), b.getId(), null));
    }
}
