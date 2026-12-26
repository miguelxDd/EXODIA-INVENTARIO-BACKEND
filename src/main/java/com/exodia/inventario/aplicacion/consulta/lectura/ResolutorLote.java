package com.exodia.inventario.aplicacion.consulta.lectura;

import com.exodia.inventario.domain.enums.TipoLectura;
import com.exodia.inventario.domain.servicio.CodigosImpresos;
import com.exodia.inventario.interfaz.dto.response.LecturaResponse;
import com.exodia.inventario.repository.contenedor.LoteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@Order(81)
@RequiredArgsConstructor
public class ResolutorLote implements ResolutorLectura {

    private final LoteRepository loteRepository;

    @Override
    public Optional<LecturaResponse> resolver(Long empresaId, String codigo) {
        return CodigosImpresos.idDeLote(codigo)
                .flatMap(id -> loteRepository.findByIdAndEmpresaId(id, empresaId))
                .map(l -> new LecturaResponse(TipoLectura.LOTE, l.getId(), codigo,
                        "Lote " + l.getNumeroLote(), null, l.getProductoId()));
    }
}
