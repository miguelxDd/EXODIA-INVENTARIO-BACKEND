package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.aplicacion.consulta.etiqueta.ContenidoEtiqueta;
import com.exodia.inventario.interfaz.dto.request.RangoEtiquetasRequest;
import com.exodia.inventario.interfaz.dto.response.RangoEtiquetasResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.exodia.inventario.aplicacion.consulta.etiqueta.CompositorEtiquetas;
import com.exodia.inventario.infraestructura.etiqueta.ImpresorEtiquetas;
import java.util.ArrayList;
import java.util.List;

/** Los códigos salen de la secuencia de la empresa, así que no se repiten aunque nunca se lleguen a usar. */
@Service
@RequiredArgsConstructor
public class RangoEtiquetasService {

    private final BarcodeService barcodes;
    private final CompositorEtiquetas compositor;
    private final ImpresorEtiquetas impresor;

    @Transactional
    public RangoEtiquetasResponse reservar(Long empresaId, RangoEtiquetasRequest request) {
        List<String> codigos = new ArrayList<>(request.cantidad());
        while (codigos.size() < request.cantidad()) {
            String codigo = barcodes.generarBarcode(empresaId);
            if (!barcodes.existeBarcode(empresaId, codigo)) {
                codigos.add(codigo);
            }
        }
        var sesion = compositor.sesion(empresaId, request.simbologia(), null);
        var etiquetas = codigos.stream()
                .map(c -> sesion.componer(new ContenidoEtiqueta("RANGO", null, c, c, "", List.of())).etiqueta())
                .toList();
        return new RangoEtiquetasResponse(codigos.getFirst(), codigos.getLast(), codigos, impresor.zpl(etiquetas));
    }
}
