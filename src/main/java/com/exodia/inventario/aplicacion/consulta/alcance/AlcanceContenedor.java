package com.exodia.inventario.aplicacion.consulta.alcance;

import com.exodia.inventario.domain.enums.TipoAlcance;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;
import com.exodia.inventario.repository.existencias.FiltroExistencias;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
public class AlcanceContenedor implements AlcanceExistencias {

    private final ContenedorRepository contenedores;

    @Override
    public TipoAlcance tipo() {
        return TipoAlcance.CONTENEDOR;
    }

    @Override
    public Alcance resolver(Long empresaId, Long id) {
        Contenedor c = contenedores.findById(id)
                .filter(x -> x.getEmpresa().getId().equals(empresaId) && Boolean.TRUE.equals(x.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Contenedor", id));
        var ruta = new ArrayList<>(RutaAlcance.hasta(c.getUbicacion()));
        ruta.add(RutaAlcance.tramo(c.getUbicacion()));
        return new Alcance(tipo(), id, c.getCodigoBarras(), c.getCodigoBarras(), c.getCodigoBarras(),
                c.getBodega().getId(), c.getProductoId(), ruta,
                new FiltroExistencias(id, "c.id = :alcanceId", "o.contenedor_id = :alcanceId", null),
                saldos -> List.of());
    }
}
