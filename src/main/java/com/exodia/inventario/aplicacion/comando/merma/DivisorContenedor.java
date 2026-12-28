package com.exodia.inventario.aplicacion.comando.merma;

import com.exodia.inventario.aplicacion.comando.AsignadorSscc;
import com.exodia.inventario.aplicacion.comando.BarcodeService;
import com.exodia.inventario.domain.modelo.catalogo.Ubicacion;
import com.exodia.inventario.domain.modelo.contenedor.Contenedor;
import com.exodia.inventario.repository.contenedor.ContenedorRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Crea el contenedor que recibe la parte separada de otro, con su misma identidad de producto y lote. */
@Component
@RequiredArgsConstructor
public class DivisorContenedor {

    private final ContenedorRepository contenedores;
    private final BarcodeService barcodeService;
    private final AsignadorSscc asignadorSscc;

    public Contenedor crearParte(Contenedor origen, Ubicacion destino) {
        Contenedor parte = Contenedor.builder()
                .empresa(origen.getEmpresa())
                .codigoBarras(barcodeService.generarBarcode(origen.getEmpresa().getId()))
                .productoId(origen.getProductoId())
                .proveedorId(origen.getProveedorId())
                .productoProveedorId(origen.getProductoProveedorId())
                .unidad(origen.getUnidad())
                .bodega(destino.getBodega())
                .ubicacion(destino)
                .precioUnitario(origen.getPrecioUnitario())
                .lote(origen.getLote())
                .numeroLote(origen.getNumeroLote())
                .fechaVencimiento(origen.getFechaVencimiento())
                .marcaId(origen.getMarcaId())
                .origenId(origen.getOrigenId())
                .paisOrigenCodigo(origen.getPaisOrigenCodigo())
                .infoGarantia(origen.getInfoGarantia())
                .estado(origen.getEstado())
                .build();
        asignadorSscc.asignar(parte);
        return contenedores.save(parte);
    }
}
