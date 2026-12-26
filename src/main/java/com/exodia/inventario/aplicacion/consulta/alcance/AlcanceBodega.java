package com.exodia.inventario.aplicacion.consulta.alcance;

import com.exodia.inventario.domain.enums.TipoAlcance;
import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.domain.servicio.CodigosImpresos;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.repository.catalogo.BodegaRepository;
import com.exodia.inventario.repository.existencias.FiltroExistencias;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class AlcanceBodega implements AlcanceExistencias {

    private final BodegaRepository bodegas;
    private final HijosDeAlcance hijos;

    @Override
    public TipoAlcance tipo() {
        return TipoAlcance.BODEGA;
    }

    @Override
    public Alcance resolver(Long empresaId, Long id) {
        Bodega bodega = bodegas.findById(id)
                .filter(b -> b.getEmpresa().getId().equals(empresaId) && Boolean.TRUE.equals(b.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Bodega", id));
        return new Alcance(tipo(), id, bodega.getCodigo(), CodigosImpresos.bodega(bodega.getCodigo()),
                bodega.getNombre(), id, null, List.of(),
                new FiltroExistencias(id, "c.bodega_id = :alcanceId", "o.bodega_id = :alcanceId",
                        "t.bodega_destino_id = :alcanceId"),
                saldos -> hijos.deEstructura(empresaId, id, null, saldos));
    }
}
