package com.exodia.inventario.aplicacion.consulta.lectura;

import com.exodia.inventario.domain.enums.TipoLectura;
import com.exodia.inventario.interfaz.dto.response.LecturaResponse;
import com.exodia.inventario.repository.picking.OrdenPickingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@Order(30)
@RequiredArgsConstructor
public class ResolutorPicking implements ResolutorLectura {

    private static final String PREFIJO = "PKG";

    private final OrdenPickingRepository repositorio;

    @Override
    public Optional<LecturaResponse> resolver(Long empresaId, String codigo) {
        if (!codigo.startsWith(PREFIJO)) {
            return Optional.empty();
        }
        return repositorio.findByEmpresaIdAndNumeroOrden(empresaId, codigo)
                .filter(e -> Boolean.TRUE.equals(e.getActivo()))
                .map(e -> new LecturaResponse(TipoLectura.PICKING, e.getId(), e.getNumeroOrden(),
                        "Orden de picking " + e.getNumeroOrden(), e.getBodega().getId(), null));
    }
}
