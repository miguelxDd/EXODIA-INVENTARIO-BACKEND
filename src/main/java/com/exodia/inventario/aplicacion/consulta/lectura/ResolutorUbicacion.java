package com.exodia.inventario.aplicacion.consulta.lectura;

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

    private final UbicacionRepository ubicacionRepository;

    @Override
    public Optional<LecturaResponse> resolver(Long empresaId, String codigo) {
        return primeraActiva(ubicacionRepository.findByBodegaEmpresaIdAndCodigoBarrasOrderById(empresaId, codigo))
                .or(() -> primeraActiva(ubicacionRepository.findByBodegaEmpresaIdAndCodigoOrderById(empresaId, codigo)))
                .map(u -> new LecturaResponse(TipoLectura.UBICACION, u.getId(), u.getCodigo(),
                        "Ubicacion " + u.getNombre(), u.getBodega().getId(), null));
    }

    private Optional<Ubicacion> primeraActiva(List<Ubicacion> ubicaciones) {
        return ubicaciones.stream().filter(u -> Boolean.TRUE.equals(u.getActivo())).findFirst();
    }
}
