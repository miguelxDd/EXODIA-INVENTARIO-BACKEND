package com.exodia.inventario.aplicacion.consulta.etiqueta;

import com.exodia.inventario.domain.enums.TipoAlcance;
import com.exodia.inventario.domain.modelo.catalogo.Bodega;
import com.exodia.inventario.domain.servicio.CodigosImpresos;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.repository.catalogo.BodegaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;

@Component
@RequiredArgsConstructor
public class FuenteEtiquetaBodega implements FuenteEtiqueta {

    private final BodegaRepository bodegas;

    @Override
    public TipoAlcance tipo() {
        return TipoAlcance.BODEGA;
    }

    @Override
    public ContenidoEtiqueta contenido(Long empresaId, Long id) {
        Bodega bodega = bodegas.findById(id)
                .filter(b -> b.getEmpresa().getId().equals(empresaId) && Boolean.TRUE.equals(b.getActivo()))
                .orElseThrow(() -> new EntidadNoEncontradaException("Bodega", id));
        var detalles = new ArrayList<String>();
        detalles.add("Bodega: " + bodega.getCodigo());
        if (bodega.getDireccion() != null && !bodega.getDireccion().isBlank()) {
            detalles.add("Direccion: " + bodega.getDireccion());
        }
        return new ContenidoEtiqueta(tipo().name(), id, CodigosImpresos.bodega(bodega.getCodigo()), bodega.getCodigo(),
                bodega.getNombre(), detalles, false, null);
    }
}
