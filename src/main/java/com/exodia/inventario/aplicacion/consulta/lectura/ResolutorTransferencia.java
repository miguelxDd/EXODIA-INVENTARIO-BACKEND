package com.exodia.inventario.aplicacion.consulta.lectura;

import com.exodia.inventario.domain.enums.TipoLectura;
import com.exodia.inventario.interfaz.dto.response.LecturaResponse;
import com.exodia.inventario.repository.transferencia.TransferenciaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@Order(20)
@RequiredArgsConstructor
public class ResolutorTransferencia implements ResolutorLectura {

    private static final String PREFIJO = "TRF";

    private final TransferenciaRepository repositorio;

    @Override
    public Optional<LecturaResponse> resolver(Long empresaId, String codigo) {
        if (!codigo.startsWith(PREFIJO)) {
            return Optional.empty();
        }
        return repositorio.findByEmpresaIdAndNumeroTransferencia(empresaId, codigo)
                .filter(e -> Boolean.TRUE.equals(e.getActivo()))
                .map(e -> new LecturaResponse(TipoLectura.TRANSFERENCIA, e.getId(), e.getNumeroTransferencia(),
                        "Transferencia " + e.getNumeroTransferencia(), e.getBodegaOrigen().getId(), null));
    }
}
