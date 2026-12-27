package com.exodia.inventario.aplicacion.consulta.etiqueta;

import com.exodia.inventario.domain.enums.TipoAlcance;
import com.exodia.inventario.domain.modelo.contenedor.Lote;
import com.exodia.inventario.domain.servicio.CodigosImpresos;
import com.exodia.inventario.exception.EntidadNoEncontradaException;
import com.exodia.inventario.infraestructura.integracion.ProductoAdapter;
import com.exodia.inventario.repository.contenedor.LoteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class FuenteEtiquetaLote implements FuenteEtiqueta {

    private final LoteRepository lotes;
    private final ProductoAdapter productos;

    @Override
    public TipoAlcance tipo() {
        return TipoAlcance.LOTE;
    }

    @Override
    public ContenidoEtiqueta contenido(Long empresaId, Long id) {
        Lote lote = lotes.findByIdAndEmpresaId(id, empresaId)
                .orElseThrow(() -> new EntidadNoEncontradaException("Lote", id));
        var ficha = productos.describir(empresaId, Set.of(lote.getProductoId())).get(lote.getProductoId());
        String producto = ficha == null ? "" : ficha.sku() + " - " + ficha.nombre();
        var detalles = new ArrayList<String>();
        if (ficha != null) {
            detalles.add("Producto: " + producto);
        }
        detalles.add("Lote: " + lote.getNumeroLote());
        detalles.add("Vence: " + (lote.getFechaVencimiento() == null ? "sin fecha" : lote.getFechaVencimiento()));
        return new ContenidoEtiqueta(tipo().name(), id, CodigosImpresos.lote(id), "Lote " + lote.getNumeroLote(),
                producto, detalles, true, new ContenidoEtiqueta.Trazable(lote.getProductoId(), producto,
                lote.getNumeroLote(), lote.getFechaVencimiento(), null));
    }
}
