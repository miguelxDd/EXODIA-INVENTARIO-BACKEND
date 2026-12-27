package com.exodia.inventario.aplicacion.comando;

import com.exodia.inventario.aplicacion.consulta.etiqueta.ContenidoEtiqueta;
import com.exodia.inventario.domain.enums.SimbologiaEtiqueta;
import com.exodia.inventario.infraestructura.etiqueta.ConstructorZpl;
import com.exodia.inventario.interfaz.dto.request.RangoEtiquetasRequest;
import com.exodia.inventario.interfaz.dto.response.RangoEtiquetasResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/** Los códigos salen de la secuencia de la empresa, así que no se repiten aunque nunca se lleguen a usar. */
@Service
@RequiredArgsConstructor
public class RangoEtiquetasService {

    private final BarcodeService barcodes;
    private final ConstructorZpl zpl;

    @Transactional
    public RangoEtiquetasResponse reservar(Long empresaId, RangoEtiquetasRequest request) {
        List<String> codigos = new ArrayList<>(request.cantidad());
        while (codigos.size() < request.cantidad()) {
            String codigo = barcodes.generarBarcode(empresaId);
            if (!barcodes.existeBarcode(empresaId, codigo)) {
                codigos.add(codigo);
            }
        }
        var simbologia = SimbologiaEtiqueta.oPorDefecto(request.simbologia());
        var disenos = codigos.stream()
                .map(c -> new ContenidoEtiqueta("RANGO", null, c, c, "", List.of()).diseno(simbologia))
                .toList();
        return new RangoEtiquetasResponse(codigos.getFirst(), codigos.getLast(), codigos, zpl.construirLote(disenos));
    }
}
