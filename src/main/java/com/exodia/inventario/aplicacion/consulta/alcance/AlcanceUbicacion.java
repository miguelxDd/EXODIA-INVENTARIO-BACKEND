package com.exodia.inventario.aplicacion.consulta.alcance;

import com.exodia.inventario.domain.enums.TipoAlcance;
import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.repository.catalogo.UbicacionRepository;
import com.exodia.inventario.repository.existencias.FiltroExistencias;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class AlcanceUbicacion implements AlcanceExistencias {

    private final UbicacionRepository ubicaciones;

    @Override
    public TipoAlcance tipo() {
        return TipoAlcance.UBICACION;
    }

    @Override
    public Alcance resolver(Long empresaId, Long id) {
        Ubicacion u = ubicaciones.findById(id)
                .filter(x -> x.getBodega().getEmpresa().getId().equals(empresaId) && Boolean.TRUE.equals(x.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Ubicación", id));
        return new Alcance(tipo(), id, u.getCodigo(), u.getCodigoBarras(), u.getNombre(), u.getBodega().getId(), null,
                RutaAlcance.hasta(u),
                new FiltroExistencias(id, "c.ubicacion_id = :alcanceId", "o.ubicacion_id = :alcanceId", null),
                saldos -> List.of());
    }
}
