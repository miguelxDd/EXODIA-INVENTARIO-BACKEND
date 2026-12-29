package com.exodia.inventario.aplicacion.consulta.lectura;

import java.util.Comparator;
import java.util.Set;
import com.exodia.inventario.domain.enums.TipoLectura;
import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;
import com.exodia.inventario.interfaz.dto.response.LecturaResponse;
import com.exodia.inventario.repository.catalogo.UbicacionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

@Component
@Order(60)
@RequiredArgsConstructor
public class ResolutorUbicacion implements ResolutorLectura {

    private final com.exodia.inventario.aplicacion.acceso.AlcanceBodegas alcanceBodegas;
    private final UbicacionRepository ubicacionRepository;

    @Override
    public Optional<LecturaResponse> resolver(Long empresaId, String codigo) {
        var visibles = alcanceBodegas.visibles(empresaId);
        return primeraActiva(visibles, ubicacionRepository.findByBodegaEmpresaIdAndCodigoBarrasOrderById(empresaId, codigo))
                .or(() -> primeraActiva(visibles, ubicacionRepository.findByBodegaEmpresaIdAndCodigoOrderById(empresaId, codigo)))
                .map(u -> new LecturaResponse(TipoLectura.UBICACION, u.getId(), u.getCodigo(),
                        "Ubicación " + u.getNombre(), u.getBodega().getId(), null));
    }

    /** Un código repetido en dos bodegas resuelve a la que se opera; no filtra, para no darlo por libre. */
    private Optional<Ubicacion> primeraActiva(Set<Long> visibles, List<Ubicacion> ubicaciones) {
        return ubicaciones.stream().filter(u -> Boolean.TRUE.equals(u.getActivo()))
                .sorted(Comparator.comparing(u -> !visibles.isEmpty() && !visibles.contains(u.getBodega().getId())))
                .findFirst();
    }
}
