package com.exodia.inventario.aplicacion.consulta.alcance;

import com.exodia.inventario.domain.enums.TipoAlcance;
import com.exodia.inventario.domain.modelo.contenedor.Lote;
import com.exodia.inventario.domain.servicio.CodigosImpresos;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.repository.contenedor.LoteRepository;
import com.exodia.inventario.repository.existencias.FiltroExistencias;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class AlcanceLote implements AlcanceExistencias {

    private final LoteRepository lotes;
    private final HijosDeAlcance hijos;

    @Override
    public TipoAlcance tipo() {
        return TipoAlcance.LOTE;
    }

    @Override
    public Alcance resolver(Long empresaId, Long id) {
        Lote lote = lotes.findByIdAndEmpresaId(id, empresaId)
                .orElseThrow(() -> new EntidadNoEncontradaException("Lote", id));
        return new Alcance(tipo(), id, lote.getNumeroLote(), CodigosImpresos.lote(id), "Lote " + lote.getNumeroLote(),
                null, lote.getProductoId(), List.of(),
                new FiltroExistencias(id, "c.lote_id = :alcanceId", "c.lote_id = :alcanceId", "c.lote_id = :alcanceId"),
                hijos::ubicacionesConExistencia);
    }
}
